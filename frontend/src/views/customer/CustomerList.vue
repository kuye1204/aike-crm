<template>
  <el-card>
    <template #header>
      <div class="card-header">
        <span>客户管理</span>
        <div class="list-actions"><BulkActions kind="customers" :filters="queryParams" @saved="loadCustomerList" /><el-button type="primary" @click="openCreateDialog">新增客户</el-button></div>
      </div>
    </template>

    <el-form :inline="true" :model="queryParams" class="search-form">
      <el-form-item label="客户名称">
        <el-input
          v-model="queryParams.customerName"
          placeholder="请输入客户名称"
          clearable
          style="width: 180px"
        />
      </el-form-item>

      <el-form-item label="来源">
        <el-select
          v-model="queryParams.source"
          placeholder="请选择来源"
          clearable
          style="width: 160px"
        >
          <el-option label="淘宝" value="淘宝" />
          <el-option label="线下介绍" value="线下介绍" />
          <el-option label="海外独立站" value="海外独立站" />
          <el-option label="朋友介绍" value="朋友介绍" />
          <el-option label="其他" value="其他" />
        </el-select>
      </el-form-item>

      <el-form-item label="等级">
        <el-select
          v-model="queryParams.level"
          placeholder="请选择等级"
          clearable
          style="width: 120px"
        >
          <el-option label="A" value="A" />
          <el-option label="B" value="B" />
          <el-option label="C" value="C" />
        </el-select>
      </el-form-item>

      <el-form-item label="状态">
        <el-select
          v-model="queryParams.status"
          placeholder="请选择状态"
          clearable
          style="width: 140px"
        >
          <el-option label="跟进中" value="跟进中" />
          <el-option label="已成交" value="已成交" />
          <el-option label="已付款" value="已付款" />
          <el-option label="暂停" value="暂停" />
          <el-option label="无效" value="无效" />
        </el-select>
      </el-form-item>

      <el-form-item>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="customerList" border style="width: 100%">
      <el-table-column prop="customerName" label="客户名称" min-width="160" />
      <el-table-column prop="contactName" label="联系人" width="120" />
      <el-table-column prop="phone" label="电话" width="150" />
      <el-table-column prop="wechat" label="微信" width="150" />
      <el-table-column prop="source" label="客户来源" width="130" />

      <el-table-column prop="level" label="等级" width="90">
        <template #default="{ row }">
          <el-tag :type="getLevelTagType(row.level)">
            {{ row.level }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column prop="status" label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="getStatusTagType(row.status)">
            {{ row.status }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />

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
        @size-change="loadCustomerList"
        @current-change="loadCustomerList"
      />
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="600px"
      destroy-on-close
    >
      <el-form
        ref="customerFormRef"
        :model="customerForm"
        :rules="customerRules"
        label-width="90px"
      >
        <el-form-item label="客户名称" prop="customerName">
          <el-input v-model="customerForm.customerName" placeholder="请输入客户名称" />
        </el-form-item>

        <el-form-item label="联系人">
          <el-input v-model="customerForm.contactName" placeholder="请输入联系人" />
        </el-form-item>

        <el-form-item label="电话">
          <el-input v-model="customerForm.phone" placeholder="请输入电话" />
        </el-form-item>

        <el-form-item label="微信">
          <el-input v-model="customerForm.wechat" placeholder="请输入微信" />
        </el-form-item>

        <el-form-item label="客户来源">
          <el-select v-model="customerForm.source" placeholder="请选择客户来源" style="width: 100%">
            <el-option label="淘宝" value="淘宝" />
            <el-option label="线下介绍" value="线下介绍" />
            <el-option label="海外独立站" value="海外独立站" />
            <el-option label="朋友介绍" value="朋友介绍" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>

        <el-form-item label="客户等级">
          <el-select v-model="customerForm.level" placeholder="请选择客户等级" style="width: 100%">
            <el-option label="A" value="A" />
            <el-option label="B" value="B" />
            <el-option label="C" value="C" />
          </el-select>
        </el-form-item>

        <el-form-item label="客户状态">
          <el-select v-model="customerForm.status" placeholder="请选择客户状态" style="width: 100%">
            <el-option label="跟进中" value="跟进中" />
            <el-option label="已成交" value="已成交" />
            <el-option label="已付款" value="已付款" />
            <el-option label="暂停" value="暂停" />
            <el-option label="无效" value="无效" />
          </el-select>
        </el-form-item>

        <el-form-item label="备注">
          <el-input
            v-model="customerForm.remark"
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
import BulkActions from '../../components/BulkActions.vue'
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getCustomerList,
  createCustomer,
  updateCustomer,
  deleteCustomer
} from '../../api/customer'

const customerList = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const dialogTitle = ref('新增客户')
const customerFormRef = ref(null)

const queryParams = reactive({
  page: 1,
  size: 10,
  customerName: '',
  source: '',
  level: '',
  status: ''
})

const customerForm = reactive({
  id: null,
  customerName: '',
  contactName: '',
  phone: '',
  wechat: '',
  source: '',
  level: '',
  status: '跟进中',
  remark: ''
})

const customerRules = {
  customerName: [
    { required: true, message: '请输入客户名称', trigger: 'blur' }
  ]
}

const loadCustomerList = async () => {
  try {
    const res = await getCustomerList(queryParams)
    customerList.value = res.records || []
    total.value = res.total || 0
  } catch (error) {
    console.error('客户列表加载失败', error)
    ElMessage.error('客户列表加载失败')
  }
}

const handleSearch = () => {
  queryParams.page = 1
  loadCustomerList()
}

const handleReset = () => {
  queryParams.page = 1
  queryParams.customerName = ''
  queryParams.source = ''
  queryParams.level = ''
  queryParams.status = ''
  loadCustomerList()
}

const resetCustomerForm = () => {
  customerForm.id = null
  customerForm.customerName = ''
  customerForm.contactName = ''
  customerForm.phone = ''
  customerForm.wechat = ''
  customerForm.source = ''
  customerForm.level = ''
  customerForm.status = '跟进中'
  customerForm.remark = ''
}

const openCreateDialog = () => {
  resetCustomerForm()
  dialogTitle.value = '新增客户'
  dialogVisible.value = true
}

const openEditDialog = (row) => {
  customerForm.id = row.id
  customerForm.customerName = row.customerName
  customerForm.contactName = row.contactName
  customerForm.phone = row.phone
  customerForm.wechat = row.wechat
  customerForm.source = row.source
  customerForm.level = row.level
  customerForm.status = row.status
  customerForm.remark = row.remark

  dialogTitle.value = '编辑客户'
  dialogVisible.value = true
}

const handleSubmit = async () => {
  if (!customerFormRef.value) return

  await customerFormRef.value.validate()

  const data = {
    customerName: customerForm.customerName,
    contactName: customerForm.contactName,
    phone: customerForm.phone,
    wechat: customerForm.wechat,
    source: customerForm.source,
    level: customerForm.level,
    status: customerForm.status,
    remark: customerForm.remark
  }

  try {
    if (customerForm.id) {
      await updateCustomer(customerForm.id, data)
      ElMessage.success('编辑成功')
    } else {
      await createCustomer(data)
      ElMessage.success('新增成功')
    }

    dialogVisible.value = false
    loadCustomerList()
  } catch (error) {
    console.error('保存客户失败', error)
    ElMessage.error('保存失败')
  }
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确认删除客户「${row.customerName}」吗？`,
      '删除确认',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )

    await deleteCustomer(row.id)
    ElMessage.success('删除成功')
    loadCustomerList()
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除客户失败', error)
      ElMessage.error('删除失败')
    }
  }
}

const getLevelTagType = (level) => {
  if (level === 'A') return 'success'
  if (level === 'B') return 'warning'
  if (level === 'C') return 'info'
  return ''
}

const getStatusTagType = (status) => {
  if (status === '已成交' || status === '已付款') return 'success'
  if (status === '跟进中') return 'primary'
  if (status === '暂停') return 'warning'
  if (status === '无效') return 'danger'
  return ''
}

onMounted(() => {
  loadCustomerList()
})
</script>

<style scoped>
.list-actions{display:flex;gap:8px;align-items:center;flex-wrap:wrap}
.card-header{gap:12px;flex-wrap:wrap}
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