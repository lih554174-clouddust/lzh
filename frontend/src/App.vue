<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, session } from './api'

const tabs = [['rooms', '发现房源'], ['appointments', '我的预约'], ['agreements', '我的租约'], ['history', '浏览记录']]
const view = ref('rooms'), user = ref(null), logged = ref(!!session.get())
const busy = ref(false), error = ref(''), records = ref([]), total = ref(0), page = ref(1)
const loginOpen = ref(false), loginBusy = ref(false), codeBusy = ref(false), countdown = ref(0)
const loginForm = reactive({ phone: '', code: '' })
const authMode = ref('password')
const accountForm = reactive({ username: '', password: '', confirmPassword: '', nickname: '' })
const filters = reactive({ provinceId: '', cityId: '', districtId: '', minRent: '', maxRent: '', orderType: '', paymentTypeId: '' })
const provinces = ref([]), cities = ref([]), districts = ref([]), payments = ref([])
const detail = ref(null), detailOpen = ref(false), detailBusy = ref(false), activeImage = ref(0)
const bookingOpen = ref(false), saving = ref(false)
const booking = reactive({ apartmentId: null, name: '', phone: '', appointmentTime: '', additionalInfo: '' })
const agreementOpen = ref(false), agreement = ref(null)
const appointmentOpen = ref(false), appointment = ref(null)
const titles = { rooms: ['找到合适的房间', '从一间好房，开始新的日常。'], appointments: ['我的看房预约', '管理看房安排，让每一次出发都有准备。'], agreements: ['我的租约', '查看租期、费用与签约状态。'], history: ['最近看过的房间', '回到你心动过的空间。'] }
const appointmentLabels = { 1: '待看房', 2: '已取消', 3: '已看房' }
const leaseLabels = { 1: '签约待确认', 2: '已签约', 3: '已取消', 4: '已到期', 5: '退租待确认', 6: '已退租', 7: '续约待确认' }
const detailApartment = computed(() => detail.value?.apartmentItemVo || {})
const photos = computed(() => detail.value?.graphVoList || [])
const money = value => value == null ? '待确认' : Number(value).toLocaleString('zh-CN')
let timer, loadSequence = 0, regionSequence = 0, detailSequence = 0

function imageUrl(url) { return url && /^(https?:\/\/|\/)/i.test(url) && !url.startsWith('//') ? url : '' }
function showError(e) { ElMessage.error(e.message || '操作失败') }
function expired() {
  ++loadSequence; ++regionSequence; ++detailSequence; busy.value = false
  session.clear(); logged.value = false; user.value = null; records.value = []; total.value = 0
  detailOpen.value = false; bookingOpen.value = false; agreementOpen.value = false; appointmentOpen.value = false
  loginOpen.value = true
}
function logout() { ++loadSequence; ++regionSequence; ++detailSequence; busy.value = false; session.clear(); logged.value = false; user.value = null; records.value = []; total.value = 0; error.value = ''; provinces.value = []; cities.value = []; districts.value = []; payments.value = []; resetFilters(false); detailOpen.value = false; bookingOpen.value = false; agreementOpen.value = false; appointmentOpen.value = false }
async function load() {
  if (!logged.value) return
  const sequence = ++loadSequence; busy.value = true; error.value = ''; records.value = []
  try {
    let result
    if (view.value === 'rooms') result = await api.rooms({ current: page.value, size: 9, ...filters })
    else if (view.value === 'history') result = await api.history({ current: page.value, size: 9 })
    else result = await api[view.value]()
    if (sequence !== loadSequence || !logged.value) return
    records.value = Array.isArray(result) ? result : result?.records || []
    total.value = Array.isArray(result) ? result.length : Number(result?.total || 0)
  } catch (e) { if (sequence === loadSequence) error.value = e.message }
  finally { if (sequence === loadSequence) busy.value = false }
}
async function init() {
  if (!logged.value) return
  const results = await Promise.allSettled([api.user(), api.provinces(), api.payments()])
  if (!logged.value) return
  if (results[0].status === 'fulfilled') user.value = results[0].value
  if (results[1].status === 'fulfilled') provinces.value = results[1].value || []
  if (results[2].status === 'fulfilled') payments.value = results[2].value || []
  const failed = results.find(r => r.status === 'rejected')
  if (failed) showError(failed.reason)
  await load()
}
function navigate(key) { view.value = key; page.value = 1; error.value = ''; records.value = []; total.value = 0; load() }
async function sendCode() {
  if (!/^1\d{10}$/.test(loginForm.phone)) return ElMessage.warning('请输入11位手机号码')
  codeBusy.value = true
  try { await api.code(loginForm.phone); countdown.value = 60; clearInterval(timer); timer = setInterval(() => { if (--countdown.value <= 0) clearInterval(timer) }, 1000); ElMessage.success('验证码已发送') } catch (e) { showError(e) } finally { codeBusy.value = false }
}
async function login() {
  if (!/^1\d{10}$/.test(loginForm.phone) || !/^\d{6}$/.test(loginForm.code)) return ElMessage.warning('请填写有效手机号和6位验证码')
  loginBusy.value = true
  try { const token = await api.login({ ...loginForm }); if (typeof token !== 'string' || !token) throw new Error('登录响应缺少令牌'); session.set(token); logged.value = true; loginOpen.value = false; booking.phone = loginForm.phone; loginForm.code = ''; await init() } catch (e) { showError(e) } finally { loginBusy.value = false }
}
function changeAuthMode() {
  accountForm.password = ''; accountForm.confirmPassword = ''; loginForm.code = ''
}
async function submitAccount() {
  if (!/^[A-Za-z][A-Za-z0-9_]{3,31}$/.test(accountForm.username)) return ElMessage.warning('账号需为4—32位字母、数字或下划线，且以字母开头')
  if (accountForm.password.length < 8 || accountForm.password.length > 64 || new TextEncoder().encode(accountForm.password).length > 72) return ElMessage.warning('密码需为8—64位，UTF-8编码不超过72字节')
  if (authMode.value === 'register' && accountForm.password !== accountForm.confirmPassword) return ElMessage.warning('两次输入的密码不一致')
  loginBusy.value = true
  try {
    const body = { username: accountForm.username, password: accountForm.password, nickname: accountForm.nickname }
    const token = await (authMode.value === 'register' ? api.register(body) : api.passwordLogin(body))
    if (typeof token !== 'string' || !token) throw new Error('登录响应缺少令牌')
    session.set(token); logged.value = true; loginOpen.value = false; booking.phone = ''
    accountForm.password = ''; accountForm.confirmPassword = ''
    ElMessage.success(authMode.value === 'register' ? '注册成功，已为你登录' : '登录成功')
    await init()
  } catch (e) { showError(e) } finally { loginBusy.value = false }
}
async function changeProvince() {
  const sequence = ++regionSequence; filters.cityId = ''; filters.districtId = ''; cities.value = []; districts.value = []
  try { if (filters.provinceId) { const result = await api.cities(filters.provinceId); if (sequence === regionSequence) cities.value = result || [] } } catch (e) { showError(e) }
}
async function changeCity() {
  const sequence = ++regionSequence; filters.districtId = ''; districts.value = []
  try { if (filters.cityId) { const result = await api.districts(filters.cityId); if (sequence === regionSequence) districts.value = result || [] } } catch (e) { showError(e) }
}
function search() {
  if (Number(filters.minRent) < 0 || Number(filters.maxRent) < 0) return ElMessage.warning('租金不能为负数')
  if (filters.minRent !== '' && filters.maxRent !== '' && Number(filters.minRent) > Number(filters.maxRent)) return ElMessage.warning('最低租金不能大于最高租金')
  page.value = 1; load()
}
function resetFilters(refresh = true) { ++regionSequence; Object.keys(filters).forEach(k => filters[k] = ''); cities.value = []; districts.value = []; if (refresh) search() }
async function openRoom(id) {
  const sequence = ++detailSequence; detail.value = null; detailOpen.value = true; detailBusy.value = true; activeImage.value = 0
  try { const result = await api.room(id); if (sequence === detailSequence) detail.value = result } catch (e) { if (sequence === detailSequence) { detailOpen.value = false; showError(e) } } finally { if (sequence === detailSequence) detailBusy.value = false }
}
function beginBooking() { booking.apartmentId = detailApartment.value.id || detail.value?.apartmentId; if (!booking.apartmentId) return ElMessage.warning('房源缺少所属公寓信息，暂不能预约'); booking.appointmentTime = ''; booking.additionalInfo = ''; bookingOpen.value = true }
async function saveBooking() {
  if (!booking.name.trim() || !/^1\d{10}$/.test(booking.phone)) return ElMessage.warning('请填写姓名和有效手机号')
  if (!booking.appointmentTime || new Date(booking.appointmentTime.replace(' ', 'T')).getTime() <= Date.now()) return ElMessage.warning('请选择未来的看房时间')
  saving.value = true
  try { await api.saveAppointment({ ...booking, name: booking.name.trim(), appointmentStatus: 1 }); bookingOpen.value = false; detailOpen.value = false; ElMessage.success('预约已提交'); navigate('appointments') } catch (e) { showError(e) } finally { saving.value = false }
}
async function openAppointment(id) { try { appointment.value = await api.appointment(id); appointmentOpen.value = true } catch (e) { showError(e) } }
async function cancelAppointment(row) {
  try {
    await ElMessageBox.confirm('确定取消这次看房预约？', '取消预约', { confirmButtonText: '确认取消', cancelButtonText: '保留预约', type: 'warning' })
    saving.value = true
    const original = await api.appointment(row.id)
    if (Number(original.appointmentStatus) !== 1) throw new Error('预约状态已变化，请刷新列表')
    await api.saveAppointment({ id: original.id, apartmentId: original.apartmentId, name: original.name, phone: original.phone, appointmentTime: original.appointmentTime, additionalInfo: original.additionalInfo, appointmentStatus: 2 })
    ElMessage.success('预约已取消'); await load()
  } catch (e) { if (e !== 'cancel' && e !== 'close') showError(e) } finally { saving.value = false }
}
async function openAgreement(id) { try { agreement.value = await api.agreement(id); agreementOpen.value = true } catch (e) { showError(e) } }
onMounted(() => { window.addEventListener('lease-auth-expired', expired); init() })
onUnmounted(() => { clearInterval(timer); window.removeEventListener('lease-auth-expired', expired) })
</script>

<template>
  <div class="app-shell">
    <header class="header"><a class="brand" href="#" @click.prevent="navigate('rooms')"><span class="brand-mark">庭</span><span>尚庭公寓<small>SHANGTING LIVING</small></span></a><nav aria-label="主导航"><button v-for="[key,label] in tabs" :key="key" :class="{ active: view === key }" @click="navigate(key)">{{ label }}</button></nav><div class="account"><template v-if="logged"><span>{{ user?.nickname || '租客' }}</span><button class="text-button" @click="logout">退出</button></template><el-button v-else type="primary" @click="loginOpen = true">登录 / 注册</el-button></div></header>
    <main>
      <section class="page-heading"><div><p class="eyebrow">尚庭 · 租住生活</p><h1>{{ titles[view][0] }}</h1><p>{{ titles[view][1] }}</p></div><div class="heading-note"><span class="line-icon">⌂</span><span>一处安心居所<br><strong>一种自在生活</strong></span></div></section>
      <section v-if="view === 'rooms'" class="filter-panel" aria-label="房源筛选">
        <div class="filter-fields">
          <label>省份<el-select v-model="filters.provinceId" placeholder="全部省份" clearable :disabled="!logged" @change="changeProvince"><el-option v-for="p in provinces" :key="p.id" :label="p.name" :value="p.id" /></el-select></label>
          <label>城市<el-select v-model="filters.cityId" placeholder="全部城市" clearable :disabled="!filters.provinceId" @change="changeCity"><el-option v-for="p in cities" :key="p.id" :label="p.name" :value="p.id" /></el-select></label>
          <label>区域<el-select v-model="filters.districtId" placeholder="全部区域" clearable :disabled="!filters.cityId"><el-option v-for="p in districts" :key="p.id" :label="p.name" :value="p.id" /></el-select></label>
          <label class="rent-filter">月租预算<em><el-input v-model="filters.minRent" type="number" min="0" aria-label="最低租金" placeholder="最低" /><span>至</span><el-input v-model="filters.maxRent" type="number" min="0" aria-label="最高租金" placeholder="最高" /></em></label>
          <label>支付方式<el-select v-model="filters.paymentTypeId" placeholder="不限" clearable :disabled="!logged"><el-option v-for="p in payments" :key="p.id" :label="p.name" :value="p.id" /></el-select></label>
          <el-button class="search-button" type="primary" :disabled="!logged" :loading="busy" @click="search">查找房源</el-button>
        </div>
        <div class="filter-bottom"><span>按区域与预算，发现适合你的空间</span><button class="text-button" @click="resetFilters()">重置条件</button></div>
      </section>
      <div class="section-toolbar"><div><h2>{{ tabs.find(t => t[0] === view)[1] }}</h2><span v-if="logged && !busy && !error">共 {{ total }} {{ view === 'rooms' || view === 'history' ? '间' : '条' }}</span></div><el-select v-if="view === 'rooms'" v-model="filters.orderType" class="sort" aria-label="排序方式" placeholder="默认排序" :disabled="!logged" @change="search"><el-option label="默认排序" value="" /><el-option label="租金从低到高" value="asc" /><el-option label="租金从高到低" value="desc" /></el-select><el-button v-else :disabled="!logged" @click="load">刷新列表</el-button></div>
      <section v-if="!logged" class="welcome-state"><div class="window-art" aria-hidden="true"><div></div><div></div><span></span></div><h2>你的新生活，从这里开始</h2><p>登录后查看在租房源、预约看房，管理你的租住安排。</p><el-button type="primary" size="large" @click="loginOpen = true">登录，开始找房</el-button><small>支持账号密码注册与登录</small></section>
      <section v-else-if="busy" class="loading-state" aria-live="polite"><el-skeleton :rows="6" animated /></section>
      <section v-else-if="error" class="empty-state" role="alert"><span class="state-icon">!</span><h3>暂时无法加载</h3><p>{{ error }}</p><el-button @click="load">重新加载</el-button></section>
      <section v-else-if="!records.length" class="empty-state"><span class="state-icon">⌂</span><h3>{{ view === 'rooms' ? '暂未找到符合条件的房间' : '这里还没有记录' }}</h3><p>{{ view === 'rooms' ? '试试其他区域，或调整租金预算。' : '去发现房源，开始安排你的看房计划。' }}</p><el-button @click="view === 'rooms' ? resetFilters() : navigate('rooms')">{{ view === 'rooms' ? '清空筛选' : '发现房源' }}</el-button></section>
      <section v-else-if="view === 'rooms' || view === 'history'" class="room-grid">
        <button v-for="room in records" :key="room.id" class="room-card" @click="openRoom(view === 'history' ? room.roomId : room.id)"><div class="room-image"><el-image v-if="imageUrl((room.graphVoList || room.roomGraphVoList)?.[0]?.url)" :src="imageUrl((room.graphVoList || room.roomGraphVoList)[0].url)" fit="cover" :alt="room.apartmentInfo?.name || room.apartmentName || '房间照片'"><template #error><div class="photo-empty">房源图片暂不可用</div></template></el-image><div v-else class="photo-empty">⌂<small>暂无房间照片</small></div><span class="image-label">{{ room.apartmentInfo?.districtName || room.districtName || '公寓房源' }}</span></div><div class="room-heading"><h3>{{ room.apartmentInfo?.name || room.apartmentName || '尚庭公寓' }}</h3><p><strong>¥{{ money(room.rent) }}</strong><span>/ 月</span></p></div><p class="room-address">{{ room.apartmentInfo?.addressDetail || [room.cityName, room.districtName].filter(Boolean).join(' · ') || '查看房源详情' }} · {{ room.roomNumber }}室</p><div class="tags"><span v-for="tag in (room.labelInfoList || []).slice(0, 3)" :key="tag.id">{{ tag.name }}</span></div></button>
      </section>
      <section v-else class="record-list">
        <article v-for="row in records" :key="row.id" class="record"><div class="record-symbol">{{ view === 'appointments' ? '约' : '租' }}</div><div class="record-copy"><span class="status">{{ view === 'appointments' ? appointmentLabels[row.appointmentStatus] || '状态待确认' : leaseLabels[row.leaseStatus] || '状态待确认' }}</span><h3>{{ row.apartmentName }} {{ row.roomNumber ? row.roomNumber + '室' : '' }}</h3><p v-if="view === 'appointments'">看房时间 · {{ row.appointmentTime }}</p><p v-else>{{ row.leaseStartDate }} 至 {{ row.leaseEndDate }}<span class="record-rent">¥{{ money(row.rent) }} / 月</span></p></div><div class="record-actions"><el-button @click="view === 'appointments' ? openAppointment(row.id) : openAgreement(row.id)">查看详情</el-button><el-button v-if="view === 'appointments' && Number(row.appointmentStatus) === 1" :loading="saving" @click="cancelAppointment(row)">取消预约</el-button></div></article>
      </section>
      <el-pagination v-if="logged && !busy && !error && total > 9 && ['rooms','history'].includes(view)" v-model:current-page="page" :page-size="9" :total="total" layout="prev, pager, next" class="pagination" @current-change="load" />
    </main>
    <footer><a class="footer-brand" href="#" @click.prevent="navigate('rooms')">尚庭公寓</a><span>让租住，回归生活。</span><span>房源 · 预约 · 租住</span></footer>

    <el-dialog v-model="loginOpen" title="欢迎来到尚庭" width="460px" class="responsive-dialog" :close-on-click-modal="false" @closed="changeAuthMode">
      <el-tabs v-model="authMode" @tab-change="changeAuthMode">
        <el-tab-pane label="账号登录" name="password" />
        <el-tab-pane label="注册账号" name="register" />
        <el-tab-pane label="短信登录" name="sms" />
      </el-tabs>
      <el-form v-if="authMode !== 'sms'" label-position="top" @submit.prevent="submitAccount">
        <el-form-item label="账号"><el-input v-model="accountForm.username" maxlength="32" placeholder="字母开头，4—32位字母、数字或下划线" autocomplete="username" :disabled="loginBusy" /></el-form-item>
        <el-form-item v-if="authMode === 'register'" label="昵称（选填）"><el-input v-model="accountForm.nickname" maxlength="20" placeholder="希望我们如何称呼你" :disabled="loginBusy" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="accountForm.password" type="password" show-password maxlength="64" placeholder="请输入8—64位密码" :autocomplete="authMode === 'register' ? 'new-password' : 'current-password'" :disabled="loginBusy" /></el-form-item>
        <el-form-item v-if="authMode === 'register'" label="确认密码"><el-input v-model="accountForm.confirmPassword" type="password" show-password maxlength="64" placeholder="请再次输入密码" autocomplete="new-password" :disabled="loginBusy" /></el-form-item>
        <el-button type="primary" native-type="submit" class="full-width" :loading="loginBusy">{{ authMode === 'register' ? '注册并登录' : '登录' }}</el-button>
        <p class="form-note">{{ authMode === 'register' ? '注册独立账号，无需短信验证码。账号不区分大小写。' : '使用已注册的账号登录；没有账号请先选择“注册账号”。' }}</p>
      </el-form>
      <el-form v-else label-position="top" @submit.prevent="login">
        <p class="form-note">短信服务暂未开通，请优先使用账号登录或注册。</p>
        <el-form-item label="手机号码"><el-input v-model="loginForm.phone" maxlength="11" placeholder="请输入手机号" autocomplete="tel" inputmode="tel" /></el-form-item>
        <el-form-item label="短信验证码"><div class="code-row"><el-input v-model="loginForm.code" maxlength="6" placeholder="6位验证码" autocomplete="one-time-code" inputmode="numeric" /><el-button :disabled="countdown > 0" :loading="codeBusy" @click="sendCode">{{ countdown ? countdown + '秒后重试' : '获取验证码' }}</el-button></div></el-form-item>
        <el-button type="primary" native-type="submit" class="full-width" :loading="loginBusy">短信登录</el-button>
      </el-form>
    </el-dialog>

    <el-drawer v-model="detailOpen" title="房间详情" size="720px" class="detail-drawer"><el-skeleton v-if="detailBusy" :rows="10" animated /><template v-else-if="detail"><div class="detail-photo"><el-image v-if="imageUrl(photos[activeImage]?.url)" :src="imageUrl(photos[activeImage].url)" fit="cover" alt="房间照片"><template #error><div class="photo-empty">图片暂不可用</div></template></el-image><div v-else class="photo-empty">暂无房间照片</div></div><div v-if="photos.length > 1" class="photo-thumbs"><button v-for="(photo,index) in photos" :key="index" :class="{selected: activeImage === index}" :aria-label="'查看第'+(index+1)+'张照片'" @click="activeImage = index"><el-image :src="imageUrl(photo.url)" fit="cover" alt="房间缩略图" /></button></div><p class="eyebrow">{{ detailApartment.cityName }} · {{ detailApartment.districtName }}</p><h2>{{ detailApartment.name }} {{ detail.roomNumber }}室</h2><p class="detail-price">¥{{ money(detail.rent) }} <small>/ 月</small></p><p class="muted">{{ detailApartment.addressDetail }}</p><div class="detail-facts"><span v-for="attr in detail.attrValueVoList || []" :key="attr.id">{{ attr.attrKeyName }}<strong>{{ attr.name }}</strong></span></div><h3>房间配套</h3><div class="tags"><span v-for="item in detail.facilityInfoList || []" :key="item.id">{{ item.name }}</span><span v-if="!detail.facilityInfoList?.length">暂无配套说明</span></div><h3>租住方案</h3><p>支付方式：{{ (detail.paymentTypeList || []).map(p => p.name).join('、') || '请咨询公寓' }}</p><p>可选租期：{{ (detail.leaseTermList || []).map(p => p.monthCount + (p.unit || '个月')).join('、') || '请咨询公寓' }}</p><p v-for="fee in detail.feeValueVoList || []" :key="fee.id">{{ fee.feeKeyName }}：{{ fee.name }}</p><div class="detail-cta"><span>实地看看，更了解你的新家</span><el-button type="primary" size="large" @click="beginBooking">预约看房</el-button></div></template></el-drawer>

    <el-dialog v-model="bookingOpen" title="预约看房" width="480px" class="responsive-dialog" :close-on-click-modal="false"><p class="dialog-intro">{{ detailApartment.name }} · 预约到公寓看房</p><el-form label-position="top" @submit.prevent="saveBooking"><el-form-item label="姓名"><el-input v-model="booking.name" maxlength="30" placeholder="请输入联系人姓名" /></el-form-item><el-form-item label="联系电话"><el-input v-model="booking.phone" maxlength="11" placeholder="请输入手机号码" /></el-form-item><el-form-item label="看房时间"><el-date-picker v-model="booking.appointmentTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="选择未来的日期与时间" :disabled-date="date => date.getTime() < new Date().setHours(0,0,0,0)" class="full-width" /></el-form-item><el-form-item label="备注（选填）"><el-input v-model="booking.additionalInfo" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="告诉我们你的看房需求" /></el-form-item><el-button type="primary" native-type="submit" class="full-width" :loading="saving">提交预约</el-button></el-form></el-dialog>

    <el-dialog v-model="appointmentOpen" title="预约详情" width="520px" class="responsive-dialog"><dl v-if="appointment" class="detail-list"><dt>公寓</dt><dd>{{ appointment.apartmentItemVo?.name }}</dd><dt>联系人</dt><dd>{{ appointment.name }}</dd><dt>电话</dt><dd>{{ appointment.phone }}</dd><dt>看房时间</dt><dd>{{ appointment.appointmentTime }}</dd><dt>状态</dt><dd>{{ appointmentLabels[appointment.appointmentStatus] }}</dd><dt>备注</dt><dd>{{ appointment.additionalInfo || '无' }}</dd></dl></el-dialog>
    <el-dialog v-model="agreementOpen" title="租约详情" width="560px" class="responsive-dialog"><dl v-if="agreement" class="detail-list"><dt>租住房间</dt><dd>{{ agreement.apartmentName }} {{ agreement.roomNumber }}室</dd><dt>承租人</dt><dd>{{ agreement.name }}</dd><dt>状态</dt><dd>{{ leaseLabels[agreement.status] }}</dd><dt>租期</dt><dd>{{ agreement.leaseStartDate }} 至 {{ agreement.leaseEndDate }}</dd><dt>月租金</dt><dd>¥{{ money(agreement.rent) }}</dd><dt>押金</dt><dd>¥{{ money(agreement.deposit) }}</dd><dt>支付方式</dt><dd>{{ agreement.paymentTypeName || '待确认' }}</dd><dt>备注</dt><dd>{{ agreement.additionalInfo || '无' }}</dd></dl><p class="form-note">确认签约、续约或退租，请联系公寓工作人员办理。</p></el-dialog>
  </div>
</template>
