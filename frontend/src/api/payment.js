import request from './request'

export function getPaymentList(params) {
  return request({
    url: '/api/payments',
    method: 'get',
    params
  })
}

export function createPayment(data) {
  return request({
    url: '/api/payments',
    method: 'post',
    data
  })
}

export function updatePayment(id, data) {
  return request({
    url: `/api/payments/${id}`,
    method: 'put',
    data
  })
}

export function deletePayment(id) {
  return request({
    url: `/api/payments/${id}`,
    method: 'delete'
  })
}

export function getPaymentsByProjectId(projectId) {
  return request({
    url: `/api/payments/project/${projectId}`,
    method: 'get'
  })
}

export function getPaymentsByCustomerId(customerId) {
  return request({
    url: `/api/payments/customer/${customerId}`,
    method: 'get'
  })
}

export function getPaymentsByQuotationId(quotationId) {
  return request({
    url: `/api/payments/quotation/${quotationId}`,
    method: 'get'
  })
}