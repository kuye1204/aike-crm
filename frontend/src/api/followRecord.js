import request from './request'

export function getFollowRecordList(params) {
  return request({
    url: '/api/follow-records',
    method: 'get',
    params
  })
}

export function createFollowRecord(data) {
  return request({
    url: '/api/follow-records',
    method: 'post',
    data
  })
}

export function updateFollowRecord(id, data) {
  return request({
    url: `/api/follow-records/${id}`,
    method: 'put',
    data
  })
}

export function deleteFollowRecord(id) {
  return request({
    url: `/api/follow-records/${id}`,
    method: 'delete'
  })
}

export function getFollowRecordsByCustomerId(customerId) {
  return request({
    url: `/api/follow-records/customer/${customerId}`,
    method: 'get'
  })
}

export function getFollowRecordsByProjectId(projectId) {
  return request({
    url: `/api/follow-records/project/${projectId}`,
    method: 'get'
  })
}