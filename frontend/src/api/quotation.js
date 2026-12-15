import request from './request'

export function getQuotationList(params) {
  return request({
    url: '/api/quotations',
    method: 'get',
    params
  })
}

export function createQuotation(data) {
  return request({
    url: '/api/quotations',
    method: 'post',
    data
  })
}

export function updateQuotation(id, data) {
  return request({
    url: `/api/quotations/${id}`,
    method: 'put',
    data
  })
}

export function deleteQuotation(id) {
  return request({
    url: `/api/quotations/${id}`,
    method: 'delete'
  })
}

export function getQuotationsByProjectId(projectId) {
  return request({
    url: `/api/quotations/project/${projectId}`,
    method: 'get'
  })
}

export function getQuotationsByCustomerId(customerId) {
  return request({
    url: `/api/quotations/customer/${customerId}`,
    method: 'get'
  })
}