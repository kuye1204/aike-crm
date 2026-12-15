import axios from 'axios'
import { ElMessage } from 'element-plus'
import { attachAuthHeader, handleResponseError } from './auth'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

// 请求拦截器
request.interceptors.request.use(
  config => attachAuthHeader(config),
  error => Promise.reject(error)
)

// 响应拦截器
request.interceptors.response.use(
  response => {
    const res = response.data

    // 后端返回 ApiResponse，code 可能是数字 200，也可能是字符串 "200"
    if (res && String(res.code) === '200') {
      return res.data
    }

    // 有些项目成功 code 是 0
    if (res && String(res.code) === '0') {
      return res.data
    }

    // 后端返回 success = true
    if (res && res.success === true) {
      return res.data
    }

    // 后端直接返回分页对象
    if (res && res.records !== undefined) {
      return res
    }

    // 后端直接返回数组
    if (Array.isArray(res)) {
      return res
    }

    ElMessage.error(res?.message || '系统异常，请稍后重试')
    return Promise.reject(new Error(res?.message || '系统异常，请稍后重试'))
  },
  error => handleResponseError(error)
)

export default request