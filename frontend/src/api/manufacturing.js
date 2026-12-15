import request from './request'
export const listProducts = (keyword = '') => request.get('/api/manufacturing/products', { params: { keyword } })
export const saveProduct = data => data.id ? request.put('/api/manufacturing/products/' + data.id, data) : request.post('/api/manufacturing/products', data)
export const quoteItems = id => request.get('/api/manufacturing/quotations/' + id + '/items')
export const saveQuote = data => data.id ? request.put('/api/manufacturing/quotations/' + data.id, data) : request.post('/api/manufacturing/quotations', data)
export const listSamples = (status = '') => request.get('/api/manufacturing/samples', { params: { status } })
export const saveSample = data => data.id ? request.put('/api/manufacturing/samples/' + data.id, data) : request.post('/api/manufacturing/samples', data)
// Load reference options across all pages, avoiding silent truncation at 10/1000 records.
export async function allPages(fetcher) {
 const result = []; let page = 1
 while (true) { const data = await fetcher({page, size: 100}); const rows = data.records || []; result.push(...rows); if (!rows.length || result.length >= Number(data.total)) return result; page++ }
}
