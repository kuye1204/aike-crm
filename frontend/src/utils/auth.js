import { ElMessage } from 'element-plus'

const TOKEN_KEY = 'token'
const USER_KEY = 'userInfo'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function getUserInfo() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

export function setUserInfo(userInfo) {
  localStorage.setItem(USER_KEY, JSON.stringify(userInfo))
}

export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

// 请求拦截：自动附加 Bearer Token
export function attachAuthHeader(config) {
  const token = getToken()
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
}

// 响应错误：统一处理 401 / 403
export function handleResponseError(error) {
  const status = error.response?.status
  const onLoginPage = window.location.pathname === '/login'

  if (status === 401) {
    clearAuth()
    if (!onLoginPage) {
      ElMessage.error('登录已过期，请重新登录')
      window.location.href = '/login'
    }
    return Promise.reject(error)
  }

  if (status === 403) {
    ElMessage.error('无权访问该资源')
    return Promise.reject(error)
  }

  ElMessage.error(error.response?.data?.message || error.message || '请求失败')
  return Promise.reject(error)
}
