<template>
  <el-card>
    <template #header>
      <div class="card-header">
        <span>跟进记录</span>
        <el-button type="primary" @click="openCreateDialog">新增跟进</el-button>
      </div>
    </template>

    <el-alert title="时间筛选仅显示未结束的跟进记录；今日包含今天已逾期的记录。已成交和无效记录请在全部中查看。" type="info" :closable="false" style="margin-bottom: 16px" />
    <el-form :inline="true" :model="queryParams" class="search-form">
      <el-form-item label="跟进时间">
        <el-select v-model="queryParams.dueStatus" style="width: 150px" @change="handleSearch">
          <el-option label="全部" value="" />
          <el-option label="已逾期" value="overdue" />
          <el-option label="今日跟进" value="today" />
          <el-option label="明日及以后" value="upcoming" />
          <el-option label="未安排时间" value="unscheduled" />
        </el-select>
      </el-form-item>
      <el-form-item label="所属客户">
        <el-select
          v-model="queryParams.customerId"
          placeholder="请选择客户"
          clearable
          filterable
          style="width: 180px"
        >
          <el-option
            v-for="customer in customerOptions"
            :key="customer.id"
            :label="customer.customerName"
            :value="customer.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="所属项目">
        <el-select
          v-model="queryParams.projectId"
          placeholder="请选择项目"
          clearable
          filterable
          style="width: 180px"
        >
          <el-option
            v-for="project in projectOptions"
            :key="project.id"
            :label="project.projectName"
            :value="project.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="跟进方式">
        <el-select
          v-model="queryParams.followType"
          placeholder="请选择方式"
          clearable
          style="width: 140px"
        >
          <el-option label="电话" value="电话" />
          <el-option label="微信" value="微信" />
          <el-option label="面谈" value="面谈" />
          <el-option label="邮件" value="邮件" />
          <el-option label="其他" value="其他" />
        </el-select>
      </el-form-item>

      <el-form-item label="结果">
        <el-select
          v-model="queryParams.result"
          placeholder="请选择结果"
          clearable
          style="width: 140px"
        >
          <el-option label="有意向" value="有意向" />
          <el-option label="待报价" value="待报价" />
          <el-option label="已报价" value="已报价" />
          <el-option label="已成交" value="已成交" />
          <el-option label="无效" value="无效" />
        </el-select>
      </el-form-item>

      <el-form-item label="跟进人">
        <el-input
          v-model="queryParams.operatorName"
          placeholder="请输入跟进人"
          clearable
          style="width: 140px"
        />
      </el-form-item>

      <el-form-item>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="followRecordList" border style="width: 100%">
      <el-table-column label="客户名称" width="160">
        <template #default="{ row }">
          {{ getCustomerName(row.customerId) }}
        </template>
      </el-table-column>

      <el-table-column label="项目名称" width="180">
        <template #default="{ row }">
          {{ getProjectName(row.projectId) }}
        </template>
      </el-table-column>

      <el-table-column prop="followType" label="跟进方式" width="110" />

      <el-table-column prop="content" label="跟进内容" min-width="240" show-overflow-tooltip />

      <el-table-column prop="result" label="结果" width="110">
        <template #default="{ row }">
          <el-tag :type="getResultTagType(row.result)">
            {{ row.result }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column prop="operatorName" label="跟进人" width="110" />

      <el-table-column prop="nextFollowTime" label="下次跟进" width="180">
        <template #default="{ row }">
          <el-tag v-if="isOverdue(row)" type="danger" size="small">逾期</el-tag>
          {{ formatDateTime(row.nextFollowTime) }}
        </template>
      </el-table-column>

      <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />

      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link @click="openEditDialog(row)">编辑</el-button>
          <el-button type="danger" link @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrapper">
      <el-pagination
        v-model:current-page="queryParams.page"
        v-model:page-size="queryParams.size"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        :total="total"
        @size-change="handleSearch"
        @current-change="loadFollowRecordList"
      />
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="650px"
      destroy-on-close
    >
      <AiFollowDraft :content="followRecordForm.content" @apply="followRecordForm.content = $event" />
      <el-form
        ref="followRecordFormRef"
        :model="followRecordForm"
        :rules="followRecordRules"
        label-width="100px"
      >
        <el-form-item label="所属客户" prop="customerId">
          <el-select
            v-model="followRecordForm.customerId"
            @change="followRecordForm.projectId = null"
            placeholder="请选择客户"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="customer in customerOptions"
              :key="customer.id"
              :label="customer.customerName"
              :value="customer.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="所属项目">
          <el-select
            v-model="followRecordForm.projectId"
            placeholder="请选择项目，可不选"
            filterable
            clearable
            style="width: 100%"
          >
            <el-option
              v-for="project in availableProjects"
              :key="project.id"
              :label="project.projectName"
              :value="project.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="跟进方式">
          <el-select
            v-model="followRecordForm.followType"
            placeholder="请选择跟进方式"
            style="width: 100%"
          >
            <el-option label="电话" value="电话" />
            <el-option label="微信" value="微信" />
            <el-option label="面谈" value="面谈" />
            <el-option label="邮件" value="邮件" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>

        <el-form-item label="跟进内容" prop="content">
          <el-input
            v-model="followRecordForm.content"
            type="textarea"
            rows="4"
            placeholder="请输入跟进内容"
          />
        </el-form-item>

        <el-form-item label="跟进结果">
          <el-select
            v-model="followRecordForm.result"
            placeholder="请选择跟进结果"
            style="width: 100%"
          >
            <el-option label="有意向" value="有意向" />
            <el-option label="待报价" value="待报价" />
            <el-option label="已报价" value="已报价" />
            <el-option label="已成交" value="已成交" />
            <el-option label="无效" value="无效" />
          </el-select>
        </el-form-item>

        <el-form-item label="跟进人">
          <el-input v-model="followRecordForm.operatorName" placeholder="请输入跟进人" />
        </el-form-item>

        <el-form-item label="下次跟进">
          <el-date-picker
            v-model="followRecordForm.nextFollowTime"
            type="datetime"
            placeholder="请选择下次跟进时间"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="备注">
          <el-input
            v-model="followRecordForm.remark"
            type="textarea"
            rows="3"
            placeholder="请输入备注"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import AiFollowDraft from "../../components/AiFollowDraft.vue"
import { useRoute } from "vue-router"
import request from "../../api/request"
const route=useRoute()
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCustomerList } from '../../api/customer'
import { getProjectList } from '../../api/project'
import {
  getFollowRecordList,
  createFollowRecord,
  updateFollowRecord,
  deleteFollowRecord
} from '../../api/followRecord'

const loading = ref(false)
const saving = ref(false)
let requestVersion = 0
const now = ref(Date.now())
let clockTimer
const isOverdue = row => row.nextFollowTime && !['已成交', '无效'].includes(row.result) && new Date(row.nextFollowTime).getTime() < now.value
const followRecordList = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const dialogTitle = ref('新增跟进')
const followRecordFormRef = ref(null)

const customerOptions = ref([])
const projectOptions = ref([])
const availableProjects = computed(() => projectOptions.value.filter(p => p.customerId === followRecordForm.customerId))

const queryParams = reactive({
  page: 1,
  size: 10,
  customerId: null,
  projectId: null,
  followType: '',
  result: '',
  operatorName: '',
  dueStatus: ''
})

const followRecordForm = reactive({
  id: null,
  customerId: null,
  projectId: null,
  followType: '微信',
  content: '',
  nextFollowTime: '',
  result: '有意向',
  operatorName: '',
  remark: ''
})

const followRecordRules = {
  customerId: [
    { required: true, message: '请选择所属客户', trigger: 'change' }
  ],
  content: [
    { required: true, message: '请输入跟进内容', trigger: 'blur' }
  ]
}

const getCustomerName = (customerId) => {
  const customer = customerOptions.value.find(item => item.id === customerId)
  return customer ? customer.customerName : customerId
}

const getProjectName = (projectId) => {
  if (!projectId) return '-'
  const project = projectOptions.value.find(item => item.id === projectId)
  return project ? project.projectName : projectId
}

const formatDateTime = (value) => {
  if (!value) return '-'
  return String(value).replace('T', ' ')
}

const loadAllOptions = async fetchPage => {
  const rows = []
  for (let page = 1; ; page++) {
    const res = await fetchPage({ page, size: 100 })
    const batch = res.records || []
    rows.push(...batch)
    if (!batch.length || rows.length >= res.total) return rows
  }
}

const loadCustomerOptions = async () => {
  try {
    customerOptions.value = await loadAllOptions(getCustomerList)
  } catch (error) {
    console.error('客户下拉加载失败', error)
    ElMessage.error('客户下拉加载失败')
  }
}

const loadProjectOptions = async () => {
  try {
    projectOptions.value = await loadAllOptions(getProjectList)
  } catch (error) {
    console.error('项目下拉加载失败', error)
    ElMessage.error('项目下拉加载失败')
  }
}

const loadFollowRecordList = async () => {
  const version = ++requestVersion
  loading.value = true
  try {
    const res = await getFollowRecordList({ ...queryParams })
    if (version !== requestVersion) return
    followRecordList.value = res.records || []
    total.value = res.total || 0
  } catch (error) {
    console.error('跟进记录加载失败', error)
    if (version === requestVersion) ElMessage.error('跟进记录加载失败')
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

const handleSearch = () => {
  queryParams.page = 1
  loadFollowRecordList()
}

const handleReset = () => {
  queryParams.page = 1
  queryParams.customerId = null
  queryParams.projectId = null
  queryParams.followType = ''
  queryParams.result = ''
  queryParams.operatorName = ''
  queryParams.dueStatus = ''
  loadFollowRecordList()
}

const resetFollowRecordForm = () => {
  followRecordForm.id = null
  followRecordForm.customerId = null
  followRecordForm.projectId = null
  followRecordForm.followType = '微信'
  followRecordForm.content = ''
  followRecordForm.nextFollowTime = ''
  followRecordForm.result = '有意向'
  followRecordForm.operatorName = ''
  followRecordForm.remark = ''
}

const openCreateDialog = () => {
  resetFollowRecordForm()
  dialogTitle.value = '新增跟进'
  dialogVisible.value = true
}

const openEditDialog = (row) => {
  followRecordForm.id = row.id
  followRecordForm.customerId = row.customerId
  followRecordForm.projectId = row.projectId || null
  followRecordForm.followType = row.followType
  followRecordForm.content = row.content
  followRecordForm.nextFollowTime = row.nextFollowTime || ''
  followRecordForm.result = row.result
  followRecordForm.operatorName = row.operatorName
  followRecordForm.remark = row.remark || ''

  dialogTitle.value = '编辑跟进'
  dialogVisible.value = true
}

const handleSubmit = async () => {
  if (!followRecordFormRef.value || saving.value) return
  const valid = await followRecordFormRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true

  const data = {
    customerId: followRecordForm.customerId,
    projectId: followRecordForm.projectId,
    followType: followRecordForm.followType,
    content: followRecordForm.content,
    nextFollowTime: followRecordForm.nextFollowTime || null,
    result: followRecordForm.result,
    operatorName: followRecordForm.operatorName,
    remark: followRecordForm.remark
  }

  try {
    if (followRecordForm.id) {
      await updateFollowRecord(followRecordForm.id, data)
      ElMessage.success('编辑成功')
    } else {
      await createFollowRecord(data)
      ElMessage.success('新增成功')
    }

    dialogVisible.value = false
    loadFollowRecordList()
  } catch (error) {
    console.error('保存跟进记录失败', error)
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确认删除这条跟进记录吗？`,
      '删除确认',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )

    await deleteFollowRecord(row.id)
    ElMessage.success('删除成功')
    if (followRecordList.value.length === 1 && queryParams.page > 1) queryParams.page--
    loadFollowRecordList()
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除跟进记录失败', error)
      ElMessage.error('删除失败')
    }
  }
}

const getResultTagType = (result) => {
  if (result === '已成交') return 'success'
  if (result === '有意向') return 'primary'
  if (result === '待报价' || result === '已报价') return 'warning'
  if (result === '无效') return 'danger'
  return 'info'
}

onUnmounted(() => clearInterval(clockTimer))
onMounted(async () => {
  queryParams.customerId = route.query.customerId ? Number(route.query.customerId) : null
  queryParams.projectId = route.query.projectId ? Number(route.query.projectId) : null
  if(route.query.recordId){try{openEditDialog(await request.get(`/api/follow-records/${Number(route.query.recordId)}`))}catch{}}
  clockTimer = setInterval(() => { now.value = Date.now() }, 60000)
  loadCustomerOptions()
  loadProjectOptions()
  loadFollowRecordList()
})
</script>

<style scoped>
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.search-form {
  margin-bottom: 16px;
}

.pagination-wrapper {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>