<template>
 <section class="work-reminders">
  <div class="heading"><div><h2>待办提醒</h2><p>今日及逾期跟进 · 未来7天及逾期交付、收款</p></div><el-button :loading="loading" @click="load">刷新提醒</el-button></div>
  <el-alert v-if="error" title="提醒加载失败，请点击刷新重试" type="error" :closable="false" />
  <el-tabs v-else v-model="active" v-loading="loading">
   <el-tab-pane :label="`客户跟进 (${data.follow.length})`" name="follow">
    <el-table :data="data.follow" max-height="320" empty-text="没有到期跟进">
     <el-table-column prop="name" label="客户" min-width="130"/><el-table-column prop="content" label="跟进内容" min-width="180" show-overflow-tooltip/>
     <el-table-column label="计划时间" width="180"><template #default="{row}">{{date(row.dueDate,true)}}</template></el-table-column>
     <el-table-column label="处理" width="100"><template #default="{row}"><el-button link type="primary" @click="$router.push({path:'/follow-records',query:{customerId:row.customerId,projectId:row.projectId||undefined,dueStatus:'',recordId:row.id}})">查看跟进</el-button></template></el-table-column>
    </el-table>
   </el-tab-pane>
   <el-tab-pane :label="`项目交付 (${data.delivery.length})`" name="delivery">
    <el-table :data="data.delivery" max-height="320" empty-text="未来7天没有待交付项目">
     <el-table-column prop="name" label="项目" min-width="180"/><el-table-column prop="stage" label="阶段" width="120"/><el-table-column label="交期" width="150"><template #default="{row}"><span :class="{late:date(row.dueDate)<data.today}">{{date(row.dueDate)}}</span></template></el-table-column>
     <el-table-column label="处理" width="100"><template #default="{row}"><el-button link type="primary" @click="$router.push({path:'/delivery',query:{projectId:row.projectId}})">查看交付</el-button></template></el-table-column>
    </el-table>
   </el-tab-pane>
   <el-tab-pane :label="`计划收款 (${data.receipts.length})`" name="receipts">
    <p class="hint">按已设置的收款计划提醒；未设置到期日的报价不会出现在这里。</p>
    <el-table :data="data.receipts" max-height="320" empty-text="没有到期或未来7天待收的计划款项">
     <el-table-column prop="quotationNo" label="报价编号" min-width="160"/><el-table-column prop="name" label="款项" width="80"/>
     <el-table-column label="未收金额" width="120"><template #default="{row}">¥{{Number(row.outstanding).toFixed(2)}}</template></el-table-column>
     <el-table-column label="到期日" width="130"><template #default="{row}"><span :class="{late:row.status==='已逾期'}">{{date(row.dueDate)}}</span></template></el-table-column>
     <el-table-column label="处理" width="100"><template #default="{row}"><el-button link type="primary" @click="$router.push({path:'/payments',query:{quotationId:row.quotationId,create:1}})">登记收款</el-button></template></el-table-column>
    </el-table>
   </el-tab-pane>
  </el-tabs>
  <div class="backup"><div><strong>数据备份</strong><p v-if="backup">{{backup.latest?'最近备份：'+backup.latest.slice(11,30).replace('T',' '):'尚未完成首次备份'}} · 已保存 {{backup.count}} 份</p><p v-if="backup?.error" class="late">{{backup.error}}</p><p v-if="backupError" class="late">备份状态读取失败，请刷新重试</p><p>自动备份每天一份，系统启动后补齐当天备份，包含数据库和合同原件。</p></div><el-button :loading="backing || backup?.running" @click="makeBackup">立即备份</el-button></div>
 </section>
</template>
<script setup>
import {ref,onMounted,onUnmounted} from 'vue'
import {ElMessage} from 'element-plus'
import request from '../api/request'
const active=ref('follow'),data=ref({follow:[],delivery:[],receipts:[],today:''}),loading=ref(false),error=ref(false),backup=ref(null),backupError=ref(false),backing=ref(false)
let timer
const date=(value,time=false)=>{if(!value)return '';const d=new Date(value);return time?d.toLocaleString('zh-CN',{hour12:false}):`${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`}
async function load(){loading.value=true;error.value=false;try{data.value=await request.get('/api/reminders')}catch{error.value=true}finally{loading.value=false}await loadBackup()}
async function loadBackup(){try{backup.value=await request.get('/api/backups');backupError.value=false}catch{backupError.value=true}}
async function makeBackup(){backing.value=true;try{await request.post('/api/backups',null,{timeout:240000});ElMessage.success('数据库和合同原件已备份并校验');}catch{}finally{backing.value=false;await loadBackup()}}
onMounted(()=>{load();timer=setInterval(load,60000)})
onUnmounted(()=>clearInterval(timer))
</script>
<style scoped>
.work-reminders{background:white;border:1px solid #e2e9e1;border-radius:12px;padding:22px;margin-bottom:24px}.heading,.backup{display:flex;justify-content:space-between;gap:20px;align-items:center}.heading h2{font-size:17px;margin:0}.heading p,.backup p,.hint{font-size:12px;color:#829083;line-height:1.7}.backup{border-top:1px solid #edf0eb;padding-top:18px;margin-top:14px}.backup p{margin:4px 0;overflow-wrap:anywhere}.late{color:#b85b42!important}@media(max-width:700px){.backup{align-items:flex-start;flex-direction:column}}
</style>
