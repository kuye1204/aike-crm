import axios from 'axios'
import { ElMessage } from 'element-plus'
import { attachAuthHeader, handleResponseError } from '../utils/auth'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

request.interceptors.request.use(
  config => attachAuthHeader(config),
  error => Promise.reject(error)
)

request.interceptors.response.use(
  response => {
    const res = response.data

    // 兼容后端统一返回格式：{ code: 200, message: 'success', data: xxx }
    if (res && (res.code === 200 || res.code === '200')) {
      return res.data
    }

    // 兼容其他可能格式
    if (res && (res.code === 0 || res.code === '0')) {
      return res.data
    }

    if (res && res.success === true) {
      return res.data
    }

    // 如果后端直接返回分页对象
    if (res && res.records !== undefined) {
      return res
    }

    // 如果后端直接返回数组
    if (Array.isArray(res)) {
      return res
    }

    ElMessage.error(res?.message || '系统异常，请稍后重试')
    return Promise.reject(new Error(res?.message || '系统异常，请稍后重试'))
  },
  error => {
    return handleResponseError(error)
  }
)

export default request