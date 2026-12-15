<template>
  <el-card>
    <template #header>
      <div class="card-header">
        <span>Gmail 连接</span>
        <div class="header-actions">
          <el-tag v-if="status?.mock" type="warning">MOCK 合成邮箱</el-tag>
          <el-tag v-else-if="status?.connected" type="success">Gmail 已连接</el-tag>
          <el-tag v-else type="info">未连接</el-tag>
          <el-button @click="refreshAll">刷新</el-button>
        </div>
      </div>
    </template>

    <el-alert
      title="仅同步指定商务标签的邮件元数据；不保存正文/附件，不发送、不回复、不群发。SENT 仅表示已发送，送达未知。"
      type="info"
      :closable="false"
      style="margin-bottom: 16px"
    />

    <div v-loading="loading" class="status-grid">
      <el-card shadow="never">
        <template #header><strong>连接状态</strong></template>
        <el-descriptions :column="1" border>
          <el-descriptions-item label="模式">{{ status?.mock ? 'MOCK（无真实 Google 凭据）' : 'REAL' }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ status?.email || '未连接' }}</el-descriptions-item>
          <el-descriptions-item label="Scope">{{ status?.scope || '—' }}</el-descriptions-item>
          <el-descriptions-item label="业务标签">{{ status?.labelName || 'AIKE-B2B' }}</el-descriptions-item>
          <el-descriptions-item label="最后同步">{{ formatDate(status?.lastSyncAt) }}</el-descriptions-item>
          <el-descriptions-item label="健康状态">
            <el-tag :type="healthType">{{ status?.status || 'DISCONNECTED' }}</el-tag>
            <span v-if="status?.lastError" class="error-text">{{ status.lastError }}</span>
          </el-descriptions-item>
        </el-descriptions>
        <div class="connect-actions">
          <el-button v-if="isAdmin && !status?.connected" type="primary" :loading="connecting" @click="connect">
            {{ status?.mock ? '连接 Mock Gmail' : '连接 Gmail' }}
          </el-button>
          <el-button v-if="isAdmin && status?.connected" type="primary" :loading="syncing" @click="sync">立即增量同步</el-button>
          <el-button v-if="isAdmin && status?.connected" type="danger" plain :loading="disconnecting" @click="disconnect">断开授权</el-button>
          <el-tag v-if="!isAdmin" type="info">只读：仅查看授权范围内的摘要</el-tag>
        </div>
      </el-card>

      <el-card shadow="never">
        <template #header><strong>授权边界</strong></template>
        <ul class="boundary-list">
          <li>只读取标签 <code>{{ status?.labelName || 'AIKE-B2B' }}</code> 的邮件元数据。</li>
          <li>不使用 <code>q</code> 搜索；只按 Gmail labelId 拉取。</li>
          <li>不保存正文、附件、完整私人邮件；不调用 send API。</li>
          <li>退信无法明确关联时进入 NEEDS_REVIEW，不猜同域名客户。</li>
          <li>连接/同步/断开仅 ADMIN；员工只能查看摘要。</li>
        </ul>
        <el-alert
          v-if="!status?.mock && !status?.realConfigured"
          title="真实 Gmail 未配置。需要负责人配置 Google Cloud OAuth 客户端后才能连接。"
          type="warning"
          :closable="false"
        />
      </el-card>
    </div>

    <el-alert
      v-if="status?.mock"
      title="当前是 MOCK 模式：不会访问真实 Google，也不会读取真实邮箱。"
      type="warning"
      :closable="false"
      style="margin-top: 16px"
    />

    <el-divider content-position="left">邮件事件</el-divider>
    <el-form :inline="true" :model="filters" class="search-form">
      <el-form-item label="状态">
        <el-select v-model="filters.emailStatus" clearable placeholder="全部" style="width: 150px">
          <el-option label="已发送 / 送达未知" value="SENT" />
          <el-option label="退信" value="BOUNCED" />
          <el-option label="已回复" value="REPLIED" />
          <el-option label="未知" value="UNKNOWN" />
        </el-select>
      </el-form-item>
      <el-form-item label="审查">
        <el-select v-model="filters.needsReview" clearable placeholder="全部" style="width: 140px">
          <el-option label="待人工关联" value="true" />
          <el-option label="已关联/已忽略" value="false" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="loadEvents">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="eventsLoading" :data="events" border style="width: 100%">
      <el-table-column label="时间" width="160">
        <template #default="{ row }">{{ formatDate(row.occurredAt) }}</template>
      </el-table-column>
      <el-table-column label="方向" width="100">
        <template #default="{ row }">{{ directionLabel(row.direction) }}</template>
      </el-table-column>
      <el-table-column label="事件" width="110">
        <template #default="{ row }">{{ eventLabel(row.eventType) }}</template>
      </el-table-column>
      <el-table-column label="邮件状态" width="160">
        <template #default="{ row }">
          <el-tag :type="eventTagType(row.emailStatus)" size="small">{{ emailLabel(row.emailStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="From → To" min-width="230" show-overflow-tooltip>
        <template #default="{ row }">{{ row.fromEmail || '—' }} → {{ row.toEmail || '—' }}</template>
      </el-table-column>
      <el-table-column label="客户" min-width="150" show-overflow-tooltip>
        <template #default="{ row }">
          <span v-if="row.customerName">#{{ row.customerId }} {{ row.customerName }}</span>
          <el-tag v-else type="warning" size="small">未关联</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="匹配" width="130">
        <template #default="{ row }">{{ matchLabel(row.matchStatus) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button v-if="isAdmin && row.needsReview" type="primary" link @click="openLink(row)">人工关联</el-button>
          <span v-else>—</span>
        </template>
      </el-table-column>
    </el-table>
    <div class="pagination-wrapper">
      <el-pagination
        v-model:current-page="filters.page"
        v-model:page-size="filters.size"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        :total="eventTotal"
        @size-change="loadEvents"
        @current-change="loadEvents"
      />
    </div>

    <template v-if="isAdmin">
      <el-divider content-position="left">同步审计</el-divider>
      <el-table :data="syncLogs" size="small" border>
        <el-table-column label="开始" width="165">
          <template #default="{ row }">{{ formatDate(row.startedAt) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" />
        <el-table-column prop="fetched" label="抓取" width="80" />
        <el-table-column prop="inserted" label="新增" width="80" />
        <el-table-column prop="needsReview" label="待审" width="80" />
        <el-table-column prop="errorCode" label="错误码" width="140" />
        <el-table-column prop="historyId" label="History ID" show-overflow-tooltip />
      </el-table>
    </template>

    <el-dialog v-model="linkVisible" title="人工关联邮件事件" width="480px">
      <el-alert title="人工关联不会合并客户，也不会改变历史邮件状态。" type="info" :closable="false" style="margin-bottom: 12px" />
      <el-select v-model="linkCustomerId" filterable placeholder="选择未合并的 B2B 客户" style="width: 100%">
        <el-option
          v-for="customer in customerOptions"
          :key="customer.id"
          :label="`#${customer.id} ${customer.customerName} (${customer.country || '国家未知'})`"
          :value="customer.id"
        />
      </el-select>
      <template #footer>
        <el-button @click="linkVisible = false">取消</el-button>
        <el-button type="primary" @click="linkEvent">确认关联</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  disconnectGmail,
  getGmailEvents,
  getGmailOAuthStart,
  getGmailStatus,
  getGmailSyncLogs,
  linkGmailEvent,
  mockConnectGmail,
  syncGmail
} from '../../api/gmail'
import { getB2bCustomers } from '../../api/b2b'
import { getUserInfo } from '../../utils/auth'

const isAdmin = getUserInfo()?.role === 'ADMIN'
const loading = ref(false)
const connecting = ref(false)
const syncing = ref(false)
const disconnecting = ref(false)
const status = ref(null)
const events = ref([])
const eventTotal = ref(0)
const eventsLoading = ref(false)
const syncLogs = ref([])
const customerOptions = ref([])
const linkVisible = ref(false)
const linkCustomerId = ref(null)
const linkEventRow = ref(null)

const filters = reactive({ page: 1, size: 10, emailStatus: '', needsReview: '' })

const loadStatus = async () => {
  loading.value = true
  try {
    status.value = await getGmailStatus()
  } finally {
    loading.value = false
  }
}
const loadEvents = async () => {
  eventsLoading.value = true
  try {
    const params = { page: filters.page, size: filters.size }
    if (filters.emailStatus) params.emailStatus = filters.emailStatus
    if (filters.needsReview) params.needsReview = filters.needsReview
    const response = await getGmailEvents(params)
    events.value = response.records || []
    eventTotal.value = response.total || 0
  } finally {
    eventsLoading.value = false
  }
}
const loadLogs = async () => {
  if (isAdmin) syncLogs.value = await getGmailSyncLogs()
}
const loadCustomers = async () => {
  const response = await getB2bCustomers({ page: 1, size: 100 })
  customerOptions.value = response.records || []
}
const refreshAll = async () => {
  await loadStatus()
  await loadEvents()
  await loadLogs()
}
const connect = async () => {
  connecting.value = true
  try {
    if (status.value?.mock) {
      await mockConnectGmail()
      ElMessage.success('Mock Gmail 已连接')
      await refreshAll()
    } else {
      const result = await getGmailOAuthStart()
      if (!result?.authorizationUrl) throw new Error('缺少授权 URL')
      window.location.href = result.authorizationUrl
    }
  } finally {
    connecting.value = false
  }
}
const sync = async () => {
  syncing.value = true
  try {
    const result = await syncGmail()
    ElMessage.success(`同步完成：抓取 ${result.fetched}，新增 ${result.inserted}，待审 ${result.needsReview}`)
    await refreshAll()
  } finally {
    syncing.value = false
  }
}
const disconnect = async () => {
  await ElMessageBox.confirm('断开后本地 token 会被清除，之后不再读取该账号。', '断开 Gmail', { type: 'warning' })
  disconnecting.value = true
  try {
    await disconnectGmail()
    ElMessage.success('已断开')
    await refreshAll()
  } finally {
    disconnecting.value = false
  }
}
const openLink = async row => {
  linkEventRow.value = row
  linkCustomerId.value = row.customerId || null
  if (!customerOptions.value.length) await loadCustomers()
  linkVisible.value = true
}
const linkEvent = async () => {
  if (!linkEventRow.value || !linkCustomerId.value) {
    ElMessage.warning('请选择客户')
    return
  }
  await linkGmailEvent(linkEventRow.value.id, linkCustomerId.value)
  ElMessage.success('已关联')
  linkVisible.value = false
  await refreshAll()
}
const resetFilters = () => {
  Object.assign(filters, { page: 1, size: 10, emailStatus: '', needsReview: '' })
  loadEvents()
}
const formatDate = value => value ? String(value).replace('T', ' ').slice(0, 16) : '—'
const emailLabel = value => ({
  SENT: '已发送 / 送达未知',
  BOUNCED: '退信',
  REPLIED: '已回复',
  UNKNOWN: '未知',
  FAILED: '发送失败'
}[value] || value || '—')
const emailTag = value => ({ SENT: 'warning', BOUNCED: 'danger', REPLIED: 'success' }[value] || 'info')
const eventLabel = value => ({
  SENT: '发出', BOUNCED: '退信', REPLIED: '回复', AUTO_REPLY: '自动回复', INBOUND: '收到'
}[value] || value || '—')
const directionLabel = value => ({ OUTBOUND: '发出', INBOUND: '收到' }[value] || value || '—')
const matchLabel = value => ({
  MATCHED: '已匹配', MANUAL: '人工关联', NEEDS_REVIEW: '待审查',
  IGNORED: '已忽略', UNMATCHED: '未匹配', DOMAIN_CANDIDATE: '域名候选'
}[value] || value || '—')
const healthType = computed(() => {
  if (status.value?.status === 'CONNECTED') return 'success'
  if (status.value?.status === 'REAUTH_REQUIRED') return 'danger'
  if (status.value?.status === 'NEEDS_LABEL') return 'warning'
  return 'info'
})
const eventTagType = emailTag

const oauthErrorLabel = code => ({
  oauth_state_invalid: '授权状态无效或已过期，请重新点击 Connect Gmail',
  oauth_cancelled: 'Google 授权被取消',
  oauth_code_missing: 'Google 未返回授权码',
  oauth_scope_missing: 'Google 未授予 gmail.metadata 权限',
  oauth_account_not_allowed: '该 Google 账号不是批准的专用测试账号',
  oauth_exchange_failed: 'Gmail 授权交换失败，请检查 Google Cloud 配置后由负责人重新授权'
}[code] || 'Gmail 授权未完成，请重试')

onMounted(async () => {
  await refreshAll()
  const params = new URLSearchParams(window.location.search)
  if (params.get('connected') === '1') {
    ElMessage.success('Gmail 授权已完成')
    window.history.replaceState({}, '', window.location.pathname)
  } else if (params.get('gmail_error')) {
    ElMessage.error(oauthErrorLabel(params.get('gmail_error')))
    window.history.replaceState({}, '', window.location.pathname)
  }
})
</script>

<style scoped>
.card-header,
.header-actions,
.connect-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}
.status-grid {
  display: grid;
  gap: 16px;
  grid-template-columns: repeat(auto-fit, minmax(330px, 1fr));
}
.boundary-list {
  margin: 0;
  padding-left: 18px;
  line-height: 2;
  color: var(--el-text-color-regular);
}
.error-text {
  margin-left: 8px;
  color: var(--el-color-danger);
  font-size: 12px;
}
.pagination-wrapper {
  margin-top: 16px;
}
</style>
