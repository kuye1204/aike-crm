<template>
  <div class="login-page">
    <div class="login-card">
      <h2>艾氪 CRM</h2>
      <p class="subtitle">用户登录</p>

      <el-form :model="form" @keyup.enter="handleLogin">
        <el-form-item>
          <el-input
            v-model="form.username"
            placeholder="请输入用户名"
            size="large"
          />
        </el-form-item>

        <el-form-item>
          <el-input
            v-model="form.password"
            placeholder="请输入密码"
            type="password"
            show-password
            size="large"
          />
        </el-form-item>

        <el-button
          type="primary"
          size="large"
          class="login-btn"
          :loading="loading"
          @click="handleLogin"
        >
          登录
        </el-button>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import request from '../api/request' // 指向 src/api/request.js
import { setToken, setUserInfo } from '../utils/auth'

const router = useRouter()
const loading = ref(false)

const form = reactive({
  username: '',
  password: ''
})

const handleLogin = async () => {
  if (!form.username) {
    ElMessage.warning('请输入用户名')
    return
  }
  if (!form.password) {
    ElMessage.warning('请输入密码')
    return
  }

  loading.value = true
  try {
    // 请求后端登录接口
    const res = await request.post('/auth/login', form)
    const data = res?.data || res

    if (!data?.token) {
      ElMessage.error('登录失败：服务器未返回 token')
      return
    }

    // 保存 token 和用户信息到 localStorage
    setToken(data.token)
    setUserInfo(data)

    ElMessage.success('登录成功')
    router.push('/')
  } catch (e) {
    console.error(e)
    // 401 由拦截器统一清理由此处理，这里回显后端具体提示
    ElMessage.error(e.response?.data?.message || e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  width: 100%;
  height: 100vh;
  background: #f3f6fb;
  display: flex;
  align-items: center;
  justify-content: center;
}

.login-card {
  width: 380px;
  padding: 36px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 10px 30px rgba(0,0,0,.08);
}

.login-card h2 {
  text-align: center;
  margin-bottom: 8px;
}

.subtitle {
  text-align: center;
  color: #888;
  margin-bottom: 28px;
}

.login-btn {
  width: 100%;
}
</style>