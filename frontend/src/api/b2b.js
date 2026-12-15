import request from '../utils/request'

export function getB2bCustomers(params) {
  return request({ url: '/api/b2b/customers', method: 'get', params })
}

export function getB2bCustomer(id) {
  return request({ url: `/api/b2b/customers/${id}`, method: 'get' })
}

export function createB2bCustomer(data) {
  return request({ url: '/api/b2b/customers', method: 'post', data })
}

export function updateB2bCustomer(id, data) {
  return request({ url: `/api/b2b/customers/${id}`, method: 'put', data })
}

export function getDuplicateCandidates(params) {
  return request({ url: '/api/b2b/customers/duplicates', method: 'get', params })
}

export function changeB2bStage(id, data) {
  return request({ url: `/api/b2b/customers/${id}/stage`, method: 'patch', data })
}

export function getB2bTimeline(id) {
  return request({ url: `/api/b2b/customers/${id}/timeline`, method: 'get' })
}

export function addB2bEmailEvent(id, data) {
  return request({ url: `/api/b2b/customers/${id}/email-events`, method: 'post', data })
}

export function getB2bEmailEvents(id) {
  return request({ url: `/api/b2b/customers/${id}/email-events`, method: 'get' })
}

export function addB2bFollowUp(id, data) {
  return request({ url: `/api/b2b/customers/${id}/follow-ups`, method: 'post', data })
}

export function getB2bFollowUps(id) {
  return request({ url: `/api/b2b/customers/${id}/follow-ups`, method: 'get' })
}

export function mergeB2bCustomer(id, data) {
  return request({ url: `/api/b2b/customers/${id}/merge`, method: 'post', data })
}
