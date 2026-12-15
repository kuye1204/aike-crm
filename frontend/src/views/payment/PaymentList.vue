<template>
  <el-card>
    <template #header>
      <div class="card-header">
        <span>收款管理</span>
        <el-button type="primary" @click="openCreateDialog">新增收款</el-button>
      </div>
    </template>

    <el-form :inline="true" :model="queryParams" class="search-form">
      <el-form-item label="收款单号">
        <el-input
          v-model="queryParams.paymentNo"
          placeholder="请输入收款单号"
          clearable
          style="width: 180px"
        />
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

      <el-form-item label="付款方式">
        <el-select
          v-model="queryParams.paymentMethod"
          placeholder="请选择方式"
          clearable
          style="width: 150px"
        >
          <el-option label="微信" value="微信" />
          <el-option label="支付宝" value="支付宝" />
          <el-option label="对公转账" value="对公转账" />
          <el-option label="现金" value="现金" />
          <el-option label="PayPal" value="PayPal" />
          <el-option label="其他" value="其他" />
        </el-select>
      </el-form-item>

      <el-form-item label="状态">
        <el-select
          v-model="queryParams.status"
          placeholder="请选择状态"
          clearable
          style="width: 140px"
        >
          <el-option label="待确认" value="待确认" />
          <el-option label="已收款" value="已收款" />
          <el-option label="部分收款" value="部分收款" />
          <el-option label="已退款" value="已退款" />
          <el-option label="作废" value="作废" />
        </el-select>
      </el-form-item>

      <el-form-item>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="paymentList" border style="width: 100%">
      <el-table-column prop="paymentNo" label="收款单号" width="150" />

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

      <el-table-column label="报价单号" width="150">
        <template #default="{ row }">
          {{ getQuotationNo(row.quotationId) }}
        </template>
      </el-table-column>

      <el-table-column prop="amount" label="收款金额" width="120">
        <template #default="{ row }">
          ¥{{ row.amount || 0 }}
        </template>
      </el-table-column>

      <el-table-column prop="paymentMethod" label="付款方式" width="120" />

      <el-table-column prop="status" label="状态" width="130">
        <template #default="{ row }">
          <el-tag :type="getStatusTagType(row.status)">
            {{ row.status }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column prop="paymentTime" label="付款时间" width="180">
        <template #default="{ row }">
          {{ formatDateTime(row.paymentTime) }}
        </template>
      </el-table-column>

      <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />

      <el-table-column label="操作" width="140">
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
        @size-change="loadPaymentList"
        @current-change="loadPaymentList"
      />
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="650px"
      destroy-on-close
    >
      <el-form
        ref="paymentFormRef"
        :model="paymentForm"
        :rules="paymentRules"
        label-width="100px"
      >
        <el-form-item label="所属客户" prop="customerId">
          <el-select
            v-model="paymentForm.customerId"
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

        <el-form-item label="所属项目" prop="projectId">
          <el-select
            v-model="paymentForm.projectId"
            placeholder="请选择项目"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="project in projectOptions"
              :key="project.id"
              :label="project.projectName"
              :value="project.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="关联报价">
          <el-select
            v-model="paymentForm.quotationId"
            placeholder="请选择报价，可不选"
            filterable
            clearable
            style="width: 100%"
          >
            <el-option
              v-for="quotation in quotationOptions"
              :key="quotation.id"
              :label="`${quotation.quotationNo} - ${quotation.title}`"
              :value="quotation.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="收款单号" prop="paymentNo">
          <el-input v-model="paymentForm.paymentNo" placeholder="请输入收款单号" />
        </el-form-item>

        <el-form-item label="收款金额">
          <el-input-number
            v-model="paymentForm.amount"
            :min="0"
            :precision="2"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="付款方式">
          <el-select
            v-model="paymentForm.paymentMethod"
            placeholder="请选择付款方式"
            style="width: 100%"
          >
            <el-option label="微信" value="微信" />
            <el-option label="支付宝" value="支付宝" />
            <el-option label="对公转账" value="对公转账" />
            <el-option label="现金" value="现金" />
            <el-option label="PayPal" value="PayPal" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>

        <el-form-item label="状态">
          <el-select
            v-model="paymentForm.status"
            placeholder="请选择状态"
            style="width: 100%"
          >
            <el-option label="待确认" value="待确认" />
            <el-option label="已收款" value="已收款" />
            <el-option label="部分收款" value="部分收款" />
            <el-option label="已退款" value="已退款" />
            <el-option label="作废" value="作废" />
          </el-select>
        </el-form-item>

        <el-form-item label="付款时间">
          <el-date-picker
            v-model="paymentForm.paymentTime"
            type="datetime"
            placeholder="请选择付款时间"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="备注">
          <el-input
            v-model="paymentForm.remark"
            type="textarea"
            rows="3"
            placeholder="请输入备注"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { allPages } from '../../api/manufacturing'
const route = useRoute()
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCustomerList } from '../../api/customer'
import { getProjectList } from '../../api/project'
import { getQuotationList } from '../../api/quotation'
import {
  getPaymentList,
  createPayment,
  updatePayment,
  deletePayment
} from '../../api/payment'

const paymentList = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const dialogTitle = ref('新增收款')
const paymentFormRef = ref(null)

const customerOptions = ref([])
const projectOptions = ref([])
const quotationOptions = ref([])

const queryParams = reactive({
  page: 1,
  size: 10,
  customerId: null,
  projectId: null,
  quotationId: null,
  paymentNo: '',
  paymentMethod: '',
  status: ''
})

const paymentForm = reactive({
  id: null,
  customerId: null,
  projectId: null,
  quotationId: null,
  paymentNo: '',
  amount: 0,
  paymentMethod: '',
  status: '已收款',
  paymentTime: '',
  remark: ''
})

const paymentRules = {
  customerId: [
    { required: true, message: '请选择所属客户', trigger: 'change' }
  ],
  projectId: [
    { required: true, message: '请选择所属项目', trigger: 'change' }
  ],
  paymentNo: [
    { required: true, message: '请输入收款单号', trigger: 'blur' }
  ]
}

const getCustomerName = (customerId) => {
  const customer = customerOptions.value.find(item => item.id === customerId)
  return customer ? customer.customerName : customerId
}

const getProjectName = (projectId) => {
  const project = projectOptions.value.find(item => item.id === projectId)
  return project ? project.projectName : projectId
}

const getQuotationNo = (quotationId) => {
  if (!quotationId) return '-'
  const quotation = quotationOptions.value.find(item => item.id === quotationId)
  return quotation ? quotation.quotationNo : quotationId
}

const formatDateTime = (value) => {
  if (!value) return '-'
  return String(value).replace('T', ' ')
}

const loadCustomerOptions = async () => {
  try {
    customerOptions.value = await allPages(getCustomerList)
  } catch (error) {
    console.error('客户下拉加载失败', error)
    ElMessage.error('客户下拉加载失败')
  }
}

const loadProjectOptions = async () => {
  try {
    projectOptions.value = await allPages(getProjectList)
  } catch (error) {
    console.error('项目下拉加载失败', error)
    ElMessage.error('项目下拉加载失败')
  }
}

const loadQuotationOptions = async () => {
  try {
    quotationOptions.value = await allPages(getQuotationList)
  } catch (error) {
    console.error('报价下拉加载失败', error)
    ElMessage.error('报价下拉加载失败')
  }
}

const loadPaymentList = async () => {
  try {
    const res = await getPaymentList(queryParams)
    paymentList.value = res.records || []
    total.value = res.total || 0
  } catch (error) {
    console.error('收款列表加载失败', error)
    ElMessage.error('收款列表加载失败')
  }
}

const handleSearch = () => {
  queryParams.page = 1
  loadPaymentList()
}

const handleReset = () => {
  queryParams.page = 1
  queryParams.customerId = null
  queryParams.projectId = null
  queryParams.quotationId = null
  queryParams.paymentNo = ''
  queryParams.paymentMethod = ''
  queryParams.status = ''
  loadPaymentList()
}

const resetPaymentForm = () => {
  paymentForm.id = null
  paymentForm.customerId = null
  paymentForm.projectId = null
  paymentForm.quotationId = null
  paymentForm.paymentNo = ''
  paymentForm.amount = 0
  paymentForm.paymentMethod = ''
  paymentForm.status = '已收款'
  paymentForm.paymentTime = ''
  paymentForm.remark = ''
}

const openCreateDialog = () => {
  resetPaymentForm()
  dialogTitle.value = '新增收款'
  dialogVisible.value = true
}

const openEditDialog = (row) => {
  paymentForm.id = row.id
  paymentForm.customerId = row.customerId
  paymentForm.projectId = row.projectId
  paymentForm.quotationId = row.quotationId || null
  paymentForm.paymentNo = row.paymentNo
  paymentForm.amount = Number(row.amount || 0)
  paymentForm.paymentMethod = row.paymentMethod
  paymentForm.status = row.status
  paymentForm.paymentTime = row.paymentTime || ''
  paymentForm.remark = row.remark || ''

  dialogTitle.value = '编辑收款'
  dialogVisible.value = true
}

const handleSubmit = async () => {
  if (!paymentFormRef.value) return

  await paymentFormRef.value.validate()

  const data = {
    customerId: paymentForm.customerId,
    projectId: paymentForm.projectId,
    quotationId: paymentForm.quotationId,
    paymentNo: paymentForm.paymentNo,
    amount: paymentForm.amount,
    paymentMethod: paymentForm.paymentMethod,
    status: paymentForm.status,
    paymentTime: paymentForm.paymentTime || null,
    remark: paymentForm.remark
  }

  try {
    if (paymentForm.id) {
      await updatePayment(paymentForm.id, data)
      ElMessage.success('编辑成功')
    } else {
      await createPayment(data)
      ElMessage.success('新增成功')
    }

    dialogVisible.value = false
    loadPaymentList()
  } catch (error) {
    console.error('保存收款失败', error)
    ElMessage.error('保存失败')
  }
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确认删除收款「${row.paymentNo}」吗？`,
      '删除确认',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )

    await deletePayment(row.id)
    ElMessage.success('删除成功')
    loadPaymentList()
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除收款失败', error)
      ElMessage.error('删除失败')
    }
  }
}

const getStatusTagType = (status) => {
  if (status === '已收款') return 'success'
  if (status === '部分收款') return 'primary'
  if (status === '待确认') return 'warning'
  if (status === '已退款') return 'info'
  if (status === '作废') return 'danger'
  return ''
}

onMounted(async () => {
  await Promise.all([loadCustomerOptions(), loadProjectOptions(), loadQuotationOptions()])
  const quote = quotationOptions.value.find(q => String(q.id) === String(route.query.quotationId))
  if (quote) {
    queryParams.quotationId = quote.id
    if (route.query.create === '1') {
      openCreateDialog()
      paymentForm.customerId = quote.customerId
      paymentForm.projectId = quote.projectId
      paymentForm.quotationId = quote.id
      paymentForm.paymentNo = 'SK' + Date.now()
      paymentForm.remark = '报价 ' + quote.quotationNo + ' 收款'
    }
  }
  loadPaymentList()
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