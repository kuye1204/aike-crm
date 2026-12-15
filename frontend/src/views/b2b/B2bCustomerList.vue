<template>
  <el-card>
    <template #header>
      <div class="card-header">
        <span>海外 B2B 客户</span>
        <div class="list-actions">
          <el-button @click="loadList">刷新</el-button>
          <el-button type="primary" @click="openCreate">新建海外客户</el-button>
        </div>
      </div>
    </template>

    <el-alert
      title="本页只记录客户、邮件事件和跟进，不发送邮件；SENT 仅表示已发送，送达未知。"
      type="info"
      :closable="false"
      style="margin-bottom: 16px"
    />

    <el-form :inline="true" :model="filters" class="search-form">
      <el-form-item label="搜索">
        <el-input v-model="filters.search" clearable placeholder="公司 / 邮箱 / 联系人" style="width: 190px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="阶段">
        <el-select v-model="filters.stage" clearable placeholder="全部" style="width: 130px">
          <el-option v-for="item in stages" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="邮件">
        <el-select v-model="filters.emailStatus" clearable placeholder="全部" style="width: 160px">
          <el-option v-for="item in emailStatuses" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="国家">
        <el-input v-model="filters.country" clearable placeholder="如 Germany" style="width: 130px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="跟进">
        <el-select v-model="filters.dueStatus" clearable placeholder="全部" style="width: 130px">
          <el-option label="已逾期" value="overdue" />
          <el-option label="今日" value="today" />
          <el-option label="今日以后" value="upcoming" />
          <el-option label="未排期" value="unscheduled" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border style="width: 100%">
      <el-table-column prop="customerName" label="公司" min-width="180" show-overflow-tooltip />
      <el-table-column prop="country" label="国家" width="110" />
      <el-table-column label="联系人" width="140">
        <template #default="{ row }">{{ row.contactName || '—' }}</template>
      </el-table-column>
      <el-table-column label="邮箱" min-width="190" show-overflow-tooltip>
        <template #default="{ row }">
          <span v-if="row.email">{{ row.email }}</span>
          <el-tag v-else type="warning" size="small">缺失邮箱</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="阶段" width="120">
        <template #default="{ row }">
          <el-tag :type="stageTagType(row.pipelineStage)" size="small">{{ stageLabel(row.pipelineStage) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="邮件状态" width="165">
        <template #default="{ row }">
          <el-tag :type="emailTagType(row.emailStatus)" size="small">{{ emailLabel(row.emailStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="下次跟进" width="165">
        <template #default="{ row }">{{ formatDate(row.nextFollowAt) }}</template>
      </el-table-column>
      <el-table-column label="负责人" width="110">
        <template #default="{ row }">{{ row.ownerName || '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link @click="openDetail(row)">详情</el-button>
          <el-button type="primary" link @click="openEdit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrapper">
      <el-pagination
        v-model:current-page="filters.page"
        v-model:page-size="filters.size"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        :total="total"
        @size-change="loadList"
        @current-change="loadList"
      />
    </div>

    <el-dialog v-model="formVisible" :title="formTitle" width="720px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="130px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="公司名称" prop="customerName">
              <el-input v-model="form.customerName" placeholder="Example B2B GmbH" @blur="checkDuplicates" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="国家" prop="country">
              <el-input v-model="form.country" placeholder="Germany" @blur="checkDuplicates" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人">
              <el-input v-model="form.contactName" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱">
              <el-input v-model="form.email" placeholder="buyer@example.test" @blur="checkDuplicates" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="电话 / 国际区号">
              <el-input v-model="form.phone" placeholder="+49 ..." />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="网站">
              <el-input v-model="form.website" placeholder="https://..." />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="公开联系渠道">
              <el-input v-model="form.publicContactChannel" placeholder="contact form / dealer page" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来源">
              <el-input v-model="form.source" placeholder="manual / referral / event" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="负责人">
              <el-input v-model="form.ownerName" placeholder="负责人" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="外部来源">
              <el-input v-model="form.externalSource" placeholder="可选；用于导入幂等" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="外部 ID">
              <el-input v-model="form.externalId" placeholder="可选；同源同 ID 不重复创建" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="3" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-alert
        v-if="duplicateCandidates.length"
        type="warning"
        :closable="false"
        title="发现去重候选：不会自动合并，请人工确认；跨公司候选不得直接合并。"
        style="margin-bottom: 12px"
      />
      <div v-if="duplicateCandidates.length" class="duplicate-list">
        <div v-for="candidate in duplicateCandidates" :key="candidate.customer.id" class="duplicate-item">
          <strong>#{{ candidate.customer.id }} {{ candidate.customer.customerName }}</strong>
          <span>{{ candidate.customer.country || '国家未知' }} · {{ candidate.customer.email || '无邮箱' }}</span>
          <el-tag type="warning" size="small">{{ candidate.reasons.join(' / ') }}</el-tag>
          <small>{{ candidate.risk }}</small>
        </div>
      </div>

      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="B2B 客户详情" size="58%">
      <div v-if="detail" v-loading="detailLoading">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="公司">{{ detail.customerName }}</el-descriptions-item>
          <el-descriptions-item label="国家">{{ detail.country || '—' }}</el-descriptions-item>
          <el-descriptions-item label="联系人">{{ detail.contactName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ detail.email || '缺失邮箱' }}</el-descriptions-item>
          <el-descriptions-item label="电话">{{ detail.phone || '—' }}</el-descriptions-item>
          <el-descriptions-item label="公开渠道">{{ detail.publicContactChannel || '—' }}</el-descriptions-item>
          <el-descriptions-item label="阶段">
            <el-tag :type="stageTagType(detail.pipelineStage)">{{ stageLabel(detail.pipelineStage) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="邮件状态">
            <el-tag :type="emailTagType(detail.emailStatus)">{{ emailLabel(detail.emailStatus) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="负责人">{{ detail.ownerName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="下次跟进">{{ formatDate(detail.nextFollowAt) }}</el-descriptions-item>
          <el-descriptions-item label="合并状态" :span="2">
            <span v-if="detail.mergedIntoId">已合并至客户 #{{ detail.mergedIntoId }}</span>
            <span v-else>未合并</span>
          </el-descriptions-item>
        </el-descriptions>

        <el-divider content-position="left">阶段推进</el-divider>
        <div class="inline-form">
          <el-select v-model="stageForm.stage" style="width: 150px">
            <el-option v-for="item in stages" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-input v-model="stageForm.ownerName" placeholder="负责人" style="width: 150px" />
          <el-input v-model="stageForm.note" placeholder="变更备注" style="width: 220px" />
          <el-button type="primary" @click="saveStage">更新阶段</el-button>
        </div>

        <el-divider content-position="left">邮件事件（只记录，不发送）</el-divider>
        <el-form :inline="true" :model="emailForm" class="inline-form">
          <el-form-item label="方向">
            <el-select v-model="emailForm.direction" style="width: 110px">
              <el-option label="发出" value="OUTBOUND" />
              <el-option label="收到" value="INBOUND" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="emailForm.status" style="width: 130px">
              <el-option label="已发送 / 送达未知" value="SENT" />
              <el-option label="失败" value="FAILED" />
              <el-option label="退信" value="BOUNCED" />
              <el-option label="已回复" value="REPLIED" />
              <el-option label="未知" value="UNKNOWN" />
            </el-select>
          </el-form-item>
          <el-form-item label="时间">
            <el-date-picker v-model="emailForm.occurredAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 190px" />
          </el-form-item>
          <el-form-item label="外部 ID">
            <el-input v-model="emailForm.externalMessageId" placeholder="可选，幂等键" style="width: 180px" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="recordEmail">记录事件</el-button>
          </el-form-item>
        </el-form>
        <el-table :data="emailEvents" size="small" border>
          <el-table-column prop="occurredAt" label="时间" width="170">
            <template #default="{ row }">{{ formatDate(row.occurredAt) }}</template>
          </el-table-column>
          <el-table-column prop="direction" label="方向" width="90" />
          <el-table-column label="状态" width="130">
            <template #default="{ row }">{{ emailLabel(row.emailStatus) }}</template>
          </el-table-column>
          <el-table-column prop="externalMessageId" label="外部 ID" show-overflow-tooltip />
        </el-table>

        <el-divider content-position="left">新增跟进</el-divider>
        <el-form :model="followForm" label-width="100px">
          <el-row :gutter="12">
            <el-col :span="16">
              <el-form-item label="跟进内容">
                <el-input v-model="followForm.content" type="textarea" :rows="3" placeholder="记录人工跟进内容，不自动群发" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="下次跟进">
                <el-date-picker v-model="followForm.nextFollowTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
              </el-form-item>
              <el-form-item label="结果">
                <el-input v-model="followForm.result" placeholder="如 待回复" />
              </el-form-item>
              <el-form-item label="处理人">
                <el-input v-model="followForm.operatorName" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-button type="primary" @click="saveFollowUp">保存跟进</el-button>
        </el-form>

        <el-divider content-position="left">时间线</el-divider>
        <el-timeline>
          <el-timeline-item v-for="(item, index) in timeline" :key="index" :timestamp="formatDate(item.at)">
            <strong>{{ item.title }}</strong>
            <div v-if="item.detail" class="timeline-detail">{{ item.detail }}</div>
            <small v-if="item.actor">处理人：{{ item.actor }}</small>
          </el-timeline-item>
        </el-timeline>

        <template v-if="isAdmin">
          <el-divider content-position="left">合并（仅管理员）</el-divider>
          <div class="inline-form">
            <el-input v-model="mergeForm.targetId" placeholder="目标客户 ID" style="width: 160px" />
            <el-input v-model="mergeForm.note" placeholder="合并备注" style="width: 220px" />
            <el-checkbox v-model="mergeForm.confirm">我确认这是人工合并</el-checkbox>
            <el-button type="danger" @click="mergeCustomer">合并</el-button>
          </div>
        </template>
      </div>
    </el-drawer>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getUserInfo } from '../../utils/auth'
import {
  addB2bEmailEvent,
  addB2bFollowUp,
  changeB2bStage,
  createB2bCustomer,
  getB2bCustomer,
  getB2bCustomers,
  getB2bEmailEvents,
  getB2bFollowUps,
  getB2bTimeline,
  getDuplicateCandidates,
  mergeB2bCustomer,
  updateB2bCustomer
} from '../../api/b2b'

const stages = [
  { value: 'LEAD', label: '线索' },
  { value: 'CONTACTED', label: '已联系' },
  { value: 'REPLIED', label: '已回复' },
  { value: 'QUALIFIED', label: '已确认需求' },
  { value: 'QUOTED', label: '已报价' },
  { value: 'WON', label: '已成交' },
  { value: 'LOST', label: '已流失' },
  { value: 'BOUNCED', label: '退信' },
  { value: 'ON_HOLD', label: '暂停' }
]

const emailStatuses = [
  { value: 'NOT_CONTACTED', label: '未联系' },
  { value: 'SENT', label: '已发送 / 送达未知' },
  { value: 'FAILED', label: '发送失败' },
  { value: 'BOUNCED', label: '退信' },
  { value: 'REPLIED', label: '已回复' },
  { value: 'UNKNOWN', label: '未知' }
]

const stageMap = Object.fromEntries(stages.map(item => [item.value, item.label]))
const emailMap = Object.fromEntries(emailStatuses.map(item => [item.value, item.label]))

const filters = reactive({
  page: 1,
  size: 10,
  search: '',
  stage: '',
  emailStatus: '',
  country: '',
  dueStatus: ''
})
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const formVisible = ref(false)
const formTitle = ref('新建海外客户')
const formRef = ref(null)
const saving = ref(false)
const duplicateCandidates = ref([])
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
const timeline = ref([])
const emailEvents = ref([])
const followUps = ref([])

const emptyForm = () => ({
  id: null,
  customerName: '',
  country: '',
  contactName: '',
  email: '',
  phone: '',
  website: '',
  publicContactChannel: '',
  source: '',
  ownerName: '',
  externalSource: '',
  externalId: '',
  remark: ''
})
const form = reactive(emptyForm())
const rules = {
  customerName: [{ required: true, message: '请填写公司名称', trigger: 'blur' }],
  country: [{ required: true, message: '请填写国家', trigger: 'blur' }]
}

const emptyStage = () => ({ stage: 'LEAD', ownerName: '', note: '' })
const stageForm = reactive(emptyStage())
const emailForm = reactive({
  direction: 'OUTBOUND',
  status: 'SENT',
  occurredAt: new Date().toISOString().slice(0, 19),
  externalSource: 'manual',
  externalMessageId: '',
  threadId: ''
})
const followForm = reactive({
  content: '',
  result: '',
  operatorName: '',
  nextFollowTime: new Date().toISOString().slice(0, 19)
})
const mergeForm = reactive({ targetId: '', note: '', confirm: false })
const isAdmin = getUserInfo()?.role === 'ADMIN'
const route = useRoute()

const loadList = async () => {
  loading.value = true
  try {
    const response = await getB2bCustomers(filters)
    rows.value = response.records || []
    total.value = response.total || 0
  } finally {
    loading.value = false
  }
}
const search = () => {
  filters.page = 1
  loadList()
}
const resetFilters = () => {
  Object.assign(filters, { page: 1, search: '', stage: '', emailStatus: '', country: '', dueStatus: '' })
  loadList()
}

const openCreate = () => {
  Object.assign(form, emptyForm())
  duplicateCandidates.value = []
  formTitle.value = '新建海外客户'
  formVisible.value = true
}
const openEdit = row => {
  Object.assign(form, emptyForm(), row)
  duplicateCandidates.value = []
  formTitle.value = '编辑海外客户'
  formVisible.value = true
}
const checkDuplicates = async () => {
  if (!form.customerName && !form.email) return
  const response = await getDuplicateCandidates({
    email: form.email,
    companyName: form.customerName,
    country: form.country,
    excludeId: form.id || undefined
  })
  duplicateCandidates.value = response.filter(item => item.customer.id !== form.id)
}
const submitForm = async () => {
  await formRef.value.validate()
  if (duplicateCandidates.value.length) {
    await ElMessageBox.confirm(
      '存在去重候选。不会自动合并；请确认不是同一家公司后再保存。',
      '人工确认',
      { type: 'warning', confirmButtonText: '仍然保存', cancelButtonText: '返回检查' }
    )
  }
  saving.value = true
  try {
    if (form.id) await updateB2bCustomer(form.id, form)
    else await createB2bCustomer(form)
    ElMessage.success('已保存')
    formVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

const loadDetail = async id => {
  detailLoading.value = true
  try {
    const [customer, time, emails, follows] = await Promise.all([
      getB2bCustomer(id),
      getB2bTimeline(id),
      getB2bEmailEvents(id),
      getB2bFollowUps(id)
    ])
    detail.value = customer
    timeline.value = time || []
    emailEvents.value = emails || []
    followUps.value = follows || []
    Object.assign(stageForm, { stage: customer.pipelineStage, ownerName: customer.ownerName || '', note: '' })
  } finally {
    detailLoading.value = false
  }
}
const openDetail = async row => {
  detailVisible.value = true
  await loadDetail(row.id)
}
const saveStage = async () => {
  if (!detail.value) return
  await changeB2bStage(detail.value.id, stageForm)
  ElMessage.success('阶段已更新')
  await loadDetail(detail.value.id)
  loadList()
}
const recordEmail = async () => {
  if (!detail.value) return
  await addB2bEmailEvent(detail.value.id, emailForm)
  ElMessage.success('邮件事件已记录（未发送）')
  await loadDetail(detail.value.id)
  loadList()
}
const saveFollowUp = async () => {
  if (!detail.value) return
  await addB2bFollowUp(detail.value.id, followForm)
  ElMessage.success('跟进已保存')
  followForm.content = ''
  followForm.result = ''
  await loadDetail(detail.value.id)
  loadList()
}
const mergeCustomer = async () => {
  if (!detail.value) return
  await ElMessageBox.confirm('合并会迁移邮件事件、阶段事件和跟进记录；源客户保留合并指向。', '确认合并', { type: 'warning' })
  await mergeB2bCustomer(detail.value.id, {
    targetId: Number(mergeForm.targetId),
    confirm: mergeForm.confirm,
    note: mergeForm.note
  })
  ElMessage.success('已合并')
  detailVisible.value = false
  loadList()
}

const stageLabel = value => stageMap[value] || value || '—'
const emailLabel = value => emailMap[value] || value || '—'
const stageTagType = value => ({ WON: 'success', LOST: 'info', BOUNCED: 'danger', ON_HOLD: 'warning', REPLIED: 'success' }[value] || 'primary')
const emailTagType = value => ({ BOUNCED: 'danger', FAILED: 'danger', REPLIED: 'success', SENT: 'warning', UNKNOWN: 'info' }[value] || 'info')
const formatDate = value => value ? String(value).replace('T', ' ').slice(0, 16) : '—'

onMounted(async () => {
  await loadList()
  const customerId = Number(route.query.customerId)
  if (Number.isFinite(customerId) && customerId > 0) await openDetail({ id: customerId })
})
</script>

<style scoped>
.card-header,
.list-actions,
.inline-form {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}
.duplicate-list {
  display: grid;
  gap: 8px;
  margin-bottom: 12px;
}
.duplicate-item {
  display: grid;
  gap: 4px;
  padding: 10px 12px;
  border: 1px solid var(--el-color-warning-light-5);
  background: var(--el-color-warning-light-9);
  border-radius: 6px;
}
.duplicate-item span,
.duplicate-item small {
  color: var(--el-text-color-secondary);
}
.timeline-detail {
  margin-top: 4px;
  white-space: pre-wrap;
}
</style>
