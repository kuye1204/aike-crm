<template>
  <section class="users-page">
    <header class="page-head">
      <div>
        <p class="eyebrow">System</p>
        <h1>用户管理</h1>
        <p class="page-sub">管理员可以创建账户、调整角色和停用账户。至少保留一个启用的管理员。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增用户</el-button>
    </header>

    <div class="crm-card">
      <div class="toolbar">
        <el-input v-model="query" clearable placeholder="搜索用户名或姓名" style="max-width: 280px" @keyup.enter="load" @clear="load" />
        <el-button @click="load">查询</el-button>
        <span class="count">{{ users.length }} 个账户</span>
      </div>
      <el-table v-loading="loading" :data="users" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名" min-width="130" />
        <el-table-column prop="realName" label="姓名" min-width="130" />
        <el-table-column label="角色" width="120">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ADMIN' ? 'danger' : 'info'">{{ roleLabel(row.role) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
        <template #empty>暂无用户</template>
      </el-table>
    </div>

    <el-dialog v-model="visible" :title="form.id ? '编辑用户' : '新增用户'" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="86px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="Boolean(form.id)" maxlength="50" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" maxlength="50" />
        </el-form-item>
        <el-form-item label="角色" prop="role">
          <el-select v-model="form.role" style="width: 100%">
            <el-option label="管理员" value="ADMIN" />
            <el-option label="员工" value="EMPLOYEE" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
        <el-form-item :label="form.id ? '新密码' : '密码'" prop="password">
          <el-input v-model="form.password" type="password" show-password :placeholder="form.id ? '留空则不修改' : '至少 8 位'" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../../utils/request'

const users = ref([])
const query = ref('')
const loading = ref(false)
const saving = ref(false)
const visible = ref(false)
const formRef = ref()
const form = reactive({ id: null, username: '', realName: '', role: 'EMPLOYEE', status: 1, password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: [{ validator: (_, value, callback) => {
    if (!form.id && (!value || value.length < 8)) callback(new Error('密码至少 8 位'))
    else if (value && value.length < 8) callback(new Error('密码至少 8 位'))
    else callback()
  }, trigger: 'blur' }]
}

function roleLabel(role) {
  return role === 'ADMIN' ? '管理员' : '员工'
}

async function load() {
  loading.value = true
  try {
    const params = query.value.trim() ? { query: query.value.trim() } : {}
    users.value = await request.get('/api/users', { params })
  } catch (error) {
    ElMessage.error(error?.message || '用户列表加载失败')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: null, username: '', realName: '', role: 'EMPLOYEE', status: 1, password: '' })
  visible.value = true
  formRef.value?.clearValidate()
}

function openEdit(row) {
  Object.assign(form, { id: row.id, username: row.username, realName: row.realName, role: row.role, status: row.status, password: '' })
  visible.value = true
  formRef.value?.clearValidate()
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = { username: form.username.trim(), realName: form.realName.trim(), role: form.role, status: form.status }
    if (form.password) payload.password = form.password
    if (form.id) await request.put(`/api/users/${form.id}`, payload)
    else await request.post('/api/users', payload)
    ElMessage.success('已保存')
    visible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.users-page { display: grid; gap: 18px; }
.page-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; }
.eyebrow { margin: 0 0 6px; font-size: 11px; letter-spacing: .14em; text-transform: uppercase; color: var(--muted, #6b7280); }
h1 { margin: 0; font-size: 28px; }
.page-sub { margin: 8px 0 0; color: var(--muted, #6b7280); font-size: 13px; }
.crm-card { background: #fff; border: 1px solid #e5e7eb; border-radius: 12px; padding: 18px; }
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.count { margin-left: auto; color: #6b7280; font-size: 12px; }
</style>
