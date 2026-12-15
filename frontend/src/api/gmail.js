import request from '../utils/request'

export function getGmailStatus() {
  return request({ url: '/api/gmail/status', method: 'get' })
}

export function getGmailOAuthStart() {
  return request({ url: '/api/gmail/oauth/start', method: 'get' })
}

export function mockConnectGmail() {
  return request({ url: '/api/gmail/mock/connect', method: 'post' })
}

export function syncGmail() {
  return request({ url: '/api/gmail/sync', method: 'post' })
}

export function disconnectGmail() {
  return request({ url: '/api/gmail/disconnect', method: 'post' })
}

export function getGmailEvents(params) {
  return request({ url: '/api/gmail/events', method: 'get', params })
}

export function linkGmailEvent(id, customerId) {
  return request({ url: `/api/gmail/events/${id}/link`, method: 'post', data: { customerId } })
}

export function getGmailSyncLogs() {
  return request({ url: '/api/gmail/sync-logs', method: 'get' })
}

export function getGmailEventMetadata(id) {
  return request({ url: `/api/gmail/events/${id}/metadata`, method: 'get' })
}

export function getGmailCandidates(id) {
  return request({ url: `/api/gmail/events/${id}/candidates`, method: 'get' })
}

export function deferGmailEvent(id) {
  return request({ url: `/api/gmail/events/${id}/defer`, method: 'post' })
}

export function markGmailNonBusiness(id) {
  return request({ url: `/api/gmail/events/${id}/non-business`, method: 'post' })
}
export function getGmailLeadSuggestion(id) {
  return request({ url: `/api/gmail/events/${id}/lead-suggestion`, method: 'get' })
}

export function createGmailLead(id, data) {
  return request({ url: `/api/gmail/events/${id}/create-lead`, method: 'post', data })
}