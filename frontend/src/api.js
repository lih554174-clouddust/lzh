const KEY = 'shangting.access-token'
export const session = {
  get: () => sessionStorage.getItem(KEY),
  set: token => sessionStorage.setItem(KEY, token),
  clear: () => sessionStorage.removeItem(KEY),
}
export async function request(path, { query = {}, body, method = 'GET', signal } = {}) {
  const params = new URLSearchParams()
  Object.entries(query).forEach(([key, value]) => { if (value !== '' && value != null) params.set(key, value) })
  const controller = new AbortController()
  const timeout = setTimeout(() => controller.abort(), 15000)
  const onAbort = () => controller.abort()
  signal?.addEventListener('abort', onAbort, { once: true })
  try {
    const response = await fetch(`/app/${path}${params.size ? '?' + params : ''}`, {
      method, signal: controller.signal,
      headers: { 'Content-Type': 'application/json', ...(session.get() ? { 'access-token': session.get() } : {}) },
      ...(body !== undefined ? { body: JSON.stringify(body) } : {}),
    })
    if (response.status === 401) { session.clear(); window.dispatchEvent(new Event('lease-auth-expired')) }
    if (!response.ok) throw new Error(response.status === 403 ? '你没有执行此操作的权限' : `服务暂不可用（${response.status}），请稍后重试`)
    const result = await response.json()
    if ([501, 601, 602].includes(result.code)) { session.clear(); window.dispatchEvent(new Event('lease-auth-expired')) }
    if (result.code !== 200) throw new Error(result.message || '操作未完成，请重试')
    return result.data
  } catch (error) {
    if (error.name === 'AbortError') throw new Error('请求超时，请稍后重试')
    if (error instanceof TypeError) throw new Error('无法连接服务，请检查网络或联系管理员')
    throw error
  } finally { clearTimeout(timeout); signal?.removeEventListener('abort', onAbort) }
}
export const api = {
  register: body => request('login/register', { method: 'POST', body }),
  passwordLogin: body => request('login/password', { method: 'POST', body }),
  code: phone => request('login/getCode', { query: { phone } }),
  login: body => request('login', { method: 'POST', body }),
  user: () => request('info'),
  provinces: () => request('region/province/list'),
  cities: id => request('region/city/listByProvinceId', { query: { id } }),
  districts: id => request('region/district/listByCityId', { query: { id } }),
  payments: () => request('payment/list'),
  rooms: query => request('room/pageItem', { query }),
  room: id => request('room/getDetailById', { query: { id } }),
  appointments: () => request('appointment/listItem'),
  appointment: id => request('appointment/getDetailById', { query: { id } }),
  saveAppointment: body => request('appointment/saveOrUpdate', { method: 'POST', body }),
  agreements: () => request('agreement/listItem'),
  agreement: id => request('agreement/getDetailById', { query: { id } }),
  history: query => request('history/pageItem', { query }),
}
