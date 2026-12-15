<template>
  <el-card>
    <ProjectContracts ref="contractsRef" />
    <template #header>
      <div class="card-header">
        <span>项目管理</span>
        <div class="list-actions"><BulkActions kind="projects" :filters="queryParams" @saved="loadProjectList" /><el-button type="primary" @click="openCreateDialog">新增项目</el-button></div>
      </div>
    </template>

    <el-form :inline="true" :model="queryParams" class="search-form">
      <el-form-item label="项目名称">
        <el-input
          v-model="queryParams.projectName"
          placeholder="请输入项目名称"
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

      <el-form-item label="项目类型">
        <el-select
          v-model="queryParams.projectType"
          placeholder="请选择类型"
          clearable
          style="width: 150px"
        >
          <el-option label="逆向抄数" value="逆向" />
          <el-option label="结构设计" value="结构设计" />
          <el-option label="外观设计" value="外观设计" />
          <el-option label="模具" value="模具" />
          <el-option label="3D打印" value="3D打印" />
          <el-option label="文件转换" value="文件转换" />
          <el-option label="其他" value="其他" />
        </el-select>
      </el-form-item>

      <el-form-item label="来源">
        <el-select
          v-model="queryParams.source"
          placeholder="请选择来源"
          clearable
          style="width: 150px"
        >
          <el-option label="淘宝" value="淘宝" />
          <el-option label="线下介绍" value="线下介绍" />
          <el-option label="海外独立站" value="海外独立站" />
          <el-option label="朋友介绍" value="朋友介绍" />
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
          <el-option label="待报价" value="待报价" />
          <el-option label="进行中" value="进行中" />
          <el-option label="已完成" value="已完成" />
          <el-option label="暂停" value="暂停" />
          <el-option label="已取消" value="已取消" />
        </el-select>
      </el-form-item>

      <el-form-item>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="projectList" border style="width: 100%">
      <el-table-column prop="projectName" label="项目名称" min-width="180" />

      <el-table-column label="项目图片" width="100">
        <template #default="{ row }">
          <el-image
            v-if="row.projectImage"
            :src="row.projectImage"
            style="width: 60px; height: 60px; border-radius: 6px"
            fit="cover"
            :preview-src-list="[row.projectImage]"
            preview-teleported
          />
          <span v-else style="color: #999">无</span>
        </template>
      </el-table-column>

      <el-table-column label="客户名称" width="160">
        <template #default="{ row }">
          {{ getCustomerName(row.customerId) }}
        </template>
      </el-table-column>

      <el-table-column prop="projectType" label="项目类型" width="120" />
      <el-table-column prop="source" label="来源" width="120" />

      <el-table-column prop="status" label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="getStatusTagType(row.status)">
            {{ row.status }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column prop="price" label="报价金额" width="120">
        <template #default="{ row }">
          ¥{{ row.price || 0 }}
        </template>
      </el-table-column>

      <el-table-column prop="paidAmount" label="已收金额" width="120">
        <template #default="{ row }">
          ¥{{ row.paidAmount || 0 }}
        </template>
      </el-table-column>

      <el-table-column
        prop="description"
        label="项目描述"
        min-width="200"
        show-overflow-tooltip
      />

      <el-table-column
        prop="remark"
        label="备注"
        min-width="160"
        show-overflow-tooltip
      />

      <el-table-column label="NAS文件夹" width="120">
        <template #default="{ row }">
          <el-button
            v-if="row.nasPath"
            type="primary"
            link
            @click="openNas(row.nasPath)"
          >
            打开文件夹
          </el-button>
          <span v-else style="color: #999">未绑定</span>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="300" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link @click="$router.push({path:'/delivery',query:{projectId:row.id}})">交付跟踪</el-button>
          <el-button type="primary" link @click="contractsRef.show(row)">合同</el-button>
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
        @size-change="loadProjectList"
        @current-change="loadProjectList"
      />
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="650px"
      destroy-on-close
    >
      <el-form
        ref="projectFormRef"
        :model="projectForm"
        :rules="projectRules"
        label-width="110px"
      >
        <el-form-item label="所属客户" prop="customerId">
          <el-select
            v-model="projectForm.customerId"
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

        <el-form-item label="项目名称" prop="projectName">
          <el-input v-model="projectForm.projectName" placeholder="请输入项目名称" />
        </el-form-item>

        <el-form-item label="项目图片">
          <el-input
            v-model="projectForm.projectImage"
            placeholder="请输入项目图片地址，例如 https://example.com/project001.jpg"
          />
        </el-form-item>

        <el-form-item label="NAS路径">
          <el-input
            v-model="projectForm.nasPath"
            placeholder="请输入NAS项目文件夹路径，例如 https://files.example.com/CRM/客户/项目"
          />
        </el-form-item>

        <el-form-item label="项目类型">
          <el-select
            v-model="projectForm.projectType"
            placeholder="请选择项目类型"
            style="width: 100%"
          >
            <el-option label="逆向抄数" value="逆向" />
            <el-option label="结构设计" value="结构设计" />
            <el-option label="外观设计" value="外观设计" />
            <el-option label="模具" value="模具" />
            <el-option label="3D打印" value="3D打印" />
            <el-option label="文件转换" value="文件转换" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>

        <el-form-item label="来源">
          <el-select
            v-model="projectForm.source"
            placeholder="请选择来源"
            style="width: 100%"
          >
            <el-option label="淘宝" value="淘宝" />
            <el-option label="线下介绍" value="线下介绍" />
            <el-option label="海外独立站" value="海外独立站" />
            <el-option label="朋友介绍" value="朋友介绍" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>

        <el-form-item label="状态">
          <el-select
            v-model="projectForm.status"
            placeholder="请选择状态"
            style="width: 100%"
          >
            <el-option label="待报价" value="待报价" />
            <el-option label="进行中" value="进行中" />
            <el-option label="已完成" value="已完成" />
            <el-option label="暂停" value="暂停" />
            <el-option label="已取消" value="已取消" />
          </el-select>
        </el-form-item>

        <el-form-item label="报价金额">
          <el-input-number
            v-model="projectForm.price"
            :min="0"
            :precision="2"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="已收金额">
          <el-input-number
            v-model="projectForm.paidAmount"
            :min="0"
            :precision="2"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="项目描述">
          <el-input
            v-model="projectForm.description"
            type="textarea"
            rows="3"
            placeholder="请输入项目描述"
          />
        </el-form-item>

        <el-form-item label="备注">
          <el-input
            v-model="projectForm.remark"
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
import ProjectContracts from "../../components/ProjectContracts.vue"
const contractsRef = ref()
import { allPages } from '../../api/manufacturing'
import BulkActions from '../../components/BulkActions.vue'
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCustomerList } from '../../api/customer'
import {
  getProjectList,
  createProject,
  updateProject,
  deleteProject
} from '../../api/project'

const customerOptions = ref([])
const projectList = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const dialogTitle = ref('新增项目')
const projectFormRef = ref(null)

const queryParams = reactive({
  page: 1,
  size: 10,
  customerId: null,
  projectName: '',
  projectType: '',
  source: '',
  status: ''
})

const projectForm = reactive({
  id: null,
  customerId: null,
  projectName: '',
  projectImage: '',
  nasPath: '',
  projectType: '',
  source: '',
  status: '待报价',
  price: 0,
  paidAmount: 0,
  description: '',
  remark: ''
})

const projectRules = {
  customerId: [
    { required: true, message: '请选择所属客户', trigger: 'change' }
  ],
  projectName: [
    { required: true, message: '请输入项目名称', trigger: 'blur' }
  ]
}

const getCustomerName = (customerId) => {
  const customer = customerOptions.value.find(item => item.id === customerId)
  return customer ? customer.customerName : customerId
}

const loadCustomerOptions = async () => {
  try {
    customerOptions.value = await allPages(getCustomerList)
  } catch (error) {
    console.error('客户下拉加载失败', error)
    ElMessage.error('客户下拉加载失败')
  }
}

const loadProjectList = async () => {
  try {
    const res = await getProjectList(queryParams)
    console.log('项目列表返回结果：', res)

    const pageData = res.data || res

    projectList.value = pageData.records || []
    total.value = pageData.total || 0
  } catch (error) {
    console.error('项目列表加载失败 error:', error)
    console.error('后端返回：', error.response)
    console.error('后端返回数据：', error.response?.data)

    ElMessage.error(error.response?.data?.message || '项目列表加载失败')
  }
}

const handleSearch = () => {
  queryParams.page = 1
  loadProjectList()
}

const handleReset = () => {
  queryParams.page = 1
  queryParams.customerId = null
  queryParams.projectName = ''
  queryParams.projectType = ''
  queryParams.source = ''
  queryParams.status = ''
  loadProjectList()
}

const resetProjectForm = () => {
  projectForm.id = null
  projectForm.customerId = null
  projectForm.projectName = ''
  projectForm.projectImage = ''
  projectForm.nasPath = ''
  projectForm.projectType = ''
  projectForm.source = ''
  projectForm.status = '待报价'
  projectForm.price = 0
  projectForm.paidAmount = 0
  projectForm.description = ''
  projectForm.remark = ''
}

const openCreateDialog = () => {
  resetProjectForm()
  dialogTitle.value = '新增项目'
  dialogVisible.value = true
}

const openEditDialog = (row) => {
  projectForm.id = row.id
  projectForm.customerId = row.customerId
  projectForm.projectName = row.projectName
  projectForm.projectImage = row.projectImage || ''
  projectForm.nasPath = row.nasPath || ''
  projectForm.projectType = row.projectType
  projectForm.source = row.source
  projectForm.status = row.status
  projectForm.price = Number(row.price || 0)
  projectForm.paidAmount = Number(row.paidAmount || 0)
  projectForm.description = row.description || ''
  projectForm.remark = row.remark || ''

  dialogTitle.value = '编辑项目'
  dialogVisible.value = true
}

const handleSubmit = async () => {
  if (!projectFormRef.value) return

  await projectFormRef.value.validate()

  const data = {
    customerId: projectForm.customerId,
    projectName: projectForm.projectName,
    projectImage: projectForm.projectImage,
    nasPath: projectForm.nasPath,
    projectType: projectForm.projectType,
    source: projectForm.source,
    status: projectForm.status,
    price: projectForm.price,
    paidAmount: projectForm.paidAmount,
    description: projectForm.description,
    remark: projectForm.remark
  }

  try {
    if (projectForm.id) {
      await updateProject(projectForm.id, data)
      ElMessage.success('编辑成功')
    } else {
      await createProject(data)
      ElMessage.success('新增成功')
    }

    dialogVisible.value = false
    loadProjectList()
  } catch (error) {
    console.error('保存项目失败', error)
    ElMessage.error('保存失败')
  }
}

const openNas = (path) => {
  window.open(path, '_blank')
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确认删除项目「${row.projectName}」吗？`,
      '删除确认',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )

    await deleteProject(row.id)
    ElMessage.success('删除成功')
    loadProjectList()
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除项目失败', error)
      ElMessage.error('删除失败')
    }
  }
}

const getStatusTagType = (status) => {
  if (status === '已完成') return 'success'
  if (status === '进行中') return 'primary'
  if (status === '待报价') return 'warning'
  if (status === '暂停') return 'info'
  if (status === '已取消') return 'danger'
  return ''
}

onMounted(() => {
  loadCustomerOptions()
  loadProjectList()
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