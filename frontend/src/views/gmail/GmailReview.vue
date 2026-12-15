<template>
  <div class="review-page">
    <div class="head">
      <div><h1>Gmail 邮件审核与客户关联</h1><p>仅使用已同步的邮件元数据；不读取正文/附件，不发送邮件。</p></div>
      <el-tag type="info">P1.2 ISOLATED</el-tag>
    </div>
    <el-alert title="NEEDS_REVIEW 邮件需人工处理；多候选禁止自动关联；unknown 保持待处理。" type="info" :closable="false" style="margin-bottom:14px" />
    <div class="toolbar">
      <el-select v-model="filters.needsReview" clearable placeholder="全部审核状态" style="width:170px" @change="load">
        <el-option label="待人工审核" value="true" />
        <el-option label="已审核/已忽略" value="false" />
      </el-select>
      <el-select v-model="filters.emailStatus" clearable placeholder="全部邮件状态" style="width:150px" @change="load">
        <el-option label="未知" value="UNKNOWN" />
        <el-option label="已回复" value="REPLIED" />
        <el-option label="已发送" value="SENT" />
      </el-select>
      <el-button @click="load" :loading="loading">刷新</el-button>
      <span class="muted">管理员可关联/暂缓/标记非业务；员工只读。</span>
    </div>
    <el-table :data="events" v-loading="loading" border max-height="620" empty-text="暂无邮件事件">
      <el-table-column label="时间" width="145"><template #default="{ row }">{{ fmt(row.occurredAt) }}</template></el-table-column>
      <el-table-column label="方向" width="78"><template #default="{ row }">{{ row.direction }}</template></el-table-column>
      <el-table-column label="发件人" min-width="150"><template #default="{ row }">{{ row.fromEmail || '-' }}</template></el-table-column>
      <el-table-column label="收件人" min-width="150"><template #default="{ row }">{{ row.toEmail || '-' }}</template></el-table-column>
      <el-table-column label="主题" min-width="210" show-overflow-tooltip><template #default="{ row }">{{ row.subject || '(无主题元数据)' }}</template></el-table-column>
      <el-table-column label="客户" min-width="145" show-overflow-tooltip><template #default="{ row }"><span v-if="row.customerName">#{{ row.customerId }} {{ row.customerName }}</span><el-tag v-else type="warning" size="small">待人工关联</el-tag></template></el-table-column>
      <el-table-column label="审核状态" width="120"><template #default="{ row }"><el-tag :type="reviewType(row.reviewStatus)">{{ reviewLabel(row.reviewStatus) }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="235" fixed="right">
        <template #default="{ row }">
          <el-button link @click="showMetadata(row)">Metadata</el-button>
          <el-button v-if="isAdmin && row.needsReview" link type="primary" @click="openLink(row)">关联客户</el-button>
          <el-button v-if="isAdmin && row.needsReview" link type="success" :disabled="isTestSubject(row)" @click="openLead(row)">创建潜在客户</el-button>
          <el-button v-if="isAdmin && row.needsReview" link type="warning" @click="defer(row)">暂不处理</el-button>
          <el-button v-if="isAdmin && row.needsReview" link type="danger" @click="nonBusiness(row)">非业务</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination v-model:current-page="filters.page" v-model:page-size="filters.size" :total="total" layout="total, prev, pager, next" @current-change="load" style="margin-top:12px" />

    <el-dialog v-model="metaVisible" title="邮件 Metadata（只读）" width="640px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="Message ID">{{ meta.messageId }}</el-descriptions-item>
        <el-descriptions-item label="发件人">{{ meta.fromEmail }}</el-descriptions-item>
        <el-descriptions-item label="收件人">{{ meta.toEmail }}</el-descriptions-item>
        <el-descriptions-item label="主题">{{ meta.subject }}</el-descriptions-item>
        <el-descriptions-item label="方向">{{ meta.direction }}</el-descriptions-item>
        <el-descriptions-item label="时间">{{ fmt(meta.occurredAt) }}</el-descriptions-item>
        <el-descriptions-item label="审核状态">{{ reviewLabel(meta.reviewStatus) }}</el-descriptions-item>
      </el-descriptions>
      <p class="muted">未读取正文或附件；仅展示事件元数据。</p>
    </el-dialog>

    <el-dialog v-model="linkVisible" title="人工关联客户" width="560px">
      <el-alert :title="candidates.length ? '发现 ' + candidates.length + ' 个候选客户，必须人工选择；系统不会自动关联。' : '无匹配客户。可由负责人另行创建客户草稿，本页面不自动创建。'" type="info" :closable="false" style="margin-bottom:12px" />
      <el-select v-model="linkCustomerId" filterable placeholder="选择候选客户" style="width:100%">
        <el-option v-for="c in candidates" :key="c.id" :label="`#${c.id} ${c.customerName} (${c.email || '邮箱缺失'})`" :value="c.id" />
      </el-select>
      <template #footer><el-button @click="linkVisible=false">取消</el-button><el-button type="primary" :disabled="!linkCustomerId" @click="confirmLink">确认关联</el-button></template>
    </el-dialog>

    <el-dialog v-model="leadVisible" title="从邮件创建潜在客户" width="720px" destroy-on-close>
      <el-alert :title="leadTest ? '该邮件 Subject 含 [TEST]，禁止创建实际客户' : '仅创建潜在客户，不自动合并、不发送邮件、不生成跟进'" :type="leadTest ? 'error' : 'info'" :closable="false" style="margin-bottom:12px" />
      <el-form ref="leadFormRef" :model="leadForm" :rules="leadRules" label-width="110px">
        <el-form-item label="公司名称" prop="customerName"><el-input v-model="leadForm.customerName" maxlength="100" /></el-form-item>
        <el-form-item label="联系人"><el-input v-model="leadForm.contactName" maxlength="50" /></el-form-item>
        <el-form-item label="邮箱" prop="email"><el-input v-model="leadForm.email" maxlength="254" /></el-form-item>
        <el-form-item label="电话"><el-input v-model="leadForm.phone" maxlength="20" /></el-form-item>
        <el-form-item label="国家或地区"><el-input v-model="leadForm.country" maxlength="64" /></el-form-item>
        <el-form-item label="来源渠道"><el-input model-value="Gmail" disabled /></el-form-item>
        <el-form-item label="客户类型"><el-input v-model="leadForm.customerType" maxlength="10" placeholder="可留空" /></el-form-item>
        <el-form-item label="客户意向">
          <el-select v-model="leadForm.pipelineStage" style="width:100%">
            <el-option v-for="item in leadStages" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="leadForm.remark" type="textarea" :rows="3" maxlength="500" /></el-form-item>
      </el-form>
      <div v-if="leadDuplicates.length" class="duplicate-list">
        <el-alert :title="'已存在 ' + leadDuplicates.length + ' 个同邮箱客户，请人工选择关联；不会重复创建'" type="warning" :closable="false" />
        <div v-for="c in leadDuplicates" :key="c.id" class="duplicate-item">
          <strong>#{{ c.id }} {{ c.customerName }}</strong>
          <span>{{ c.email || '邮箱缺失' }} · {{ c.country || '国家未知' }}</span>
          <el-button type="primary" link @click="linkDuplicate(c)">关联此客户</el-button>
        </div>
      </div>
      <template #footer>
        <el-button @click="leadVisible=false">取消</el-button>
        <el-button v-if="!leadDuplicates.length" type="primary" :loading="leadSaving" :disabled="leadTest" @click="submitLead">确认创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createGmailLead, deferGmailEvent, getGmailCandidates, getGmailEventMetadata, getGmailEvents, getGmailLeadSuggestion, linkGmailEvent, markGmailNonBusiness } from '../../api/gmail'
import { getUserInfo } from '../../utils/auth'

const isAdmin = getUserInfo()?.role === 'ADMIN'
const router = useRouter()
const events = ref([])
const total = ref(0)
const loading = ref(false)
const metaVisible = ref(false)
const meta = ref({})
const linkVisible = ref(false)
const linkEventRow = ref(null)
const candidates = ref([])
const linkCustomerId = ref(null)
const leadVisible = ref(false)
const leadSaving = ref(false)
const leadTest = ref(false)
const leadEvent = ref(null)
const leadDuplicates = ref([])
const leadFormRef = ref(null)
const leadStages = [
  { value: 'LEAD', label: '线索' },
  { value: 'CONTACTED', label: '已联系' },
  { value: 'REPLIED', label: '已回复' },
  { value: 'QUALIFIED', label: '已确认需求' },
  { value: 'QUOTED', label: '已报价' },
  { value: 'WON', label: '已成交' },
  { value: 'LOST', label: '已流失' },
  { value: 'ON_HOLD', label: '暂停' }
]
const emptyLead = () => ({ customerName: '', contactName: '', email: '', phone: '', country: '', customerType: '', pipelineStage: 'LEAD', remark: '' })
const leadForm = reactive(emptyLead())
const leadRules = {
  customerName: [{ required: true, message: '请填写公司名称', trigger: 'blur' }],
  email: [{ required: true, message: '请填写邮箱', trigger: 'blur' }, { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}
const filters = reactive({ page: 1, size: 20, needsReview: '', emailStatus: '' })

const reviewMap = { PENDING_REVIEW: '待审核', DEFERRED: '暂缓', NON_BUSINESS: '非业务', LINKED: '已关联', UNLINKED: '未关联' }
const reviewLabel = s => reviewMap[s] || s || '未知'
const reviewType = s => s === 'LINKED' ? 'success' : s === 'NON_BUSINESS' ? 'info' : s === 'DEFERRED' ? 'warning' : 'danger'
const fmt = v => v ? String(v).replace('T', ' ').slice(0, 19) : ''

async function load() {
  loading.value = true
  try {
    const params = { page: filters.page, size: filters.size }
    if (filters.needsReview) params.needsReview = filters.needsReview
    if (filters.emailStatus) params.emailStatus = filters.emailStatus
    const res = await getGmailEvents(params)
    events.value = res.records || []
    total.value = res.total || 0
  } finally { loading.value = false }
}
async function showMetadata(row) {
  try { meta.value = await getGmailEventMetadata(row.id); metaVisible.value = true } catch (e) { ElMessage.error(e?.message || '读取 Metadata 失败') }
}
async function openLink(row) {
  try {
    candidates.value = await getGmailCandidates(row.id)
    linkEventRow.value = row
    linkCustomerId.value = null
    linkVisible.value = true
  } catch (e) { ElMessage.error(e?.message || '读取候选客户失败') }
}
async function confirmLink() {
  try {
    await linkGmailEvent(linkEventRow.value.id, linkCustomerId.value)
    ElMessage.success('已人工关联')
    linkVisible.value = false
    await load()
  } catch (e) { ElMessage.error(e?.message || '关联失败') }
}
async function defer(row) {
  try { await ElMessageBox.confirm('确认暂不处理？该邮件会保持待审核。', '暂不处理', { type: 'warning' }); await deferGmailEvent(row.id); ElMessage.success('已暂缓'); await load() } catch {}
}
async function nonBusiness(row) {
  try { await ElMessageBox.confirm('确认标记为非业务邮件？', '标记非业务', { type: 'warning' }); await markGmailNonBusiness(row.id); ElMessage.success('已标记非业务'); await load() } catch {}
}
function isTestSubject(row) {
  return String(row?.subject || '').toUpperCase().includes('[TEST]')
}
function goCustomer(id) {
  router.push({ path: '/b2b-customers', query: { customerId: String(id) } })
}
async function openLead(row) {
  leadEvent.value = row
  Object.assign(leadForm, emptyLead())
  leadDuplicates.value = []
  leadTest.value = isTestSubject(row)
  leadVisible.value = true
  try {
    const suggestion = await getGmailLeadSuggestion(row.id)
    leadForm.email = suggestion.email || ''
    leadTest.value = !!suggestion.testProtected
  } catch (e) { ElMessage.error(e?.message || '读取邮箱失败') }
}
async function submitLead() {
  await leadFormRef.value.validate()
  if (leadTest.value) { ElMessage.error('测试邮件禁止创建实际客户'); return }
  leadSaving.value = true
  try {
    const result = await createGmailLead(leadEvent.value.id, leadForm)
    if (result.status === 'DUPLICATE') {
      leadDuplicates.value = result.duplicates || []
      ElMessage.warning('存在同邮箱客户，请人工选择关联')
      return
    }
    leadVisible.value = false
    ElMessage.success(result.status === 'ALREADY_LINKED' ? '邮件已关联客户' : '潜在客户已创建并关联')
    if (result.customerId) goCustomer(result.customerId)
  } finally { leadSaving.value = false }
}
async function linkDuplicate(customer) {
  try {
    await linkGmailEvent(leadEvent.value.id, customer.id)
    ElMessage.success('已人工关联或确认')
    leadVisible.value = false
    goCustomer(customer.id)
  } catch (e) { ElMessage.error(e?.message || '关联失败') }
}
onMounted(load)
</script>

<style scoped>
.review-page { max-width: 1600px; }
.head { display:flex; justify-content:space-between; align-items:flex-start; gap:16px; margin-bottom:14px; }
.head h1 { margin:0; font-size:24px; } .head p { margin:6px 0 0; color:#77847c; font-size:13px; }
.toolbar { display:flex; gap:8px; align-items:center; flex-wrap:wrap; margin-bottom:12px; }
.muted { color:#8a978b; font-size:12px; }
.duplicate-list { display:grid; gap:8px; margin-top:8px; }
.duplicate-item { display:grid; gap:4px; padding:10px 12px; border:1px solid var(--el-color-warning-light-5); background:var(--el-color-warning-light-9); border-radius:6px; }
.duplicate-item span { color:var(--el-text-color-secondary); font-size:12px; }
</style>