<template>
 <section class="m-page" v-loading="loading">
  <div class="m-head"><div><h2>设计交付工作台</h2><p>逆向抄数 · 外观设计 · 结构设计 ｜ 来稿 → 定价定期 → 制作 → 验收交付 → 售后</p></div><el-button @click="$router.push('/projects')">项目管理 / 新建项目</el-button></div>
  <el-alert v-if="error" :title="error" type="error" :closable="false" class="m-alert"/>
  <div class="m-state"><span>全部项目 {{rows.length}}</span><span>待确认 {{rows.filter(r=>['需求确认','报价待确认'].includes(r.stage)).length}}</span><span>交付逾期 {{rows.filter(overdue).length}}</span><span>售后处理中 {{rows.filter(r=>r.stage==='售后中').length}}</span></div>
  <div class="m-tools"><el-input v-model="keyword" placeholder="项目或客户名称" clearable/><el-select v-model="stage" placeholder="全部阶段" clearable><el-option v-for="s in stages" :key="s" :value="s" :label="s"/></el-select><el-checkbox v-model="onlyOverdue">只看逾期</el-checkbox><el-button @click="load">刷新</el-button></div>
  <el-table :data="filtered" stripe><el-table-column prop="projectName" label="项目" min-width="170"/><el-table-column prop="customerName" label="客户" min-width="120"/><el-table-column label="服务 / 来源" min-width="150"><template #default="{row}">{{row.projectType==='逆向'?'逆向抄数':row.projectType}}<div class="m-note">{{row.source || '未填写来源'}}</div></template></el-table-column><el-table-column label="阶段" width="130"><template #default="{row}"><el-tag>{{row.stage}}</el-tag><div v-if="['暂停','已取消'].includes(row.projectStatus)" class="m-note">{{row.projectStatus}}</div></template></el-table-column><el-table-column label="约定交期" width="170"><template #default="{row}">{{row.dueDate || '待确认'}} <el-tag v-if="overdue(row)" size="small" type="danger">逾期</el-tag></template></el-table-column><el-table-column label="约定价格" width="140"><template #default="{row}">{{row.agreedPrice==null?'待确认':'¥ '+Number(row.agreedPrice).toFixed(2)}}</template></el-table-column><el-table-column prop="revisionCount" label="修改轮次" width="90"/><el-table-column label="操作" width="110"><template #default="{row}"><el-button link type="primary" @click="edit(row.projectId)">跟进交付</el-button></template></el-table-column><template #empty>暂无匹配项目，可先在项目管理中新增</template></el-table>
  <el-dialog v-model="open" :title="form.projectName+' · 交付跟踪'" width="min(1020px,96vw)" :close-on-click-modal="false" destroy-on-close>
   <el-alert v-if="['暂停','已取消'].includes(form.projectStatus)" title="此项目已暂停或取消，请先在项目管理中恢复后再更新交付。" type="warning" :closable="false"/>
   <el-tabs v-model="tabName"><el-tab-pane label="需求与进度" name="form">
    <el-form :model="form" label-position="top" class="m-form m-grid">
     <el-form-item label="当前阶段"><el-select v-model="form.stage"><el-option v-for="s in stages" :key="s" :value="s" :label="s"/></el-select></el-form-item>
     <el-form-item label="约定交付日期"><el-date-picker v-model="form.dueDate" value-format="YYYY-MM-DD" placeholder="与客户确认的日期" @clear="form.dueDate=null"/></el-form-item>
     <el-form-item label="约定总价（人民币）"><el-input-number v-model="form.agreedPrice" :min="0" :max="99999999.99" :precision="2" placeholder="待确认"/></el-form-item><el-form-item label="价格与交期确认"><el-checkbox v-model="form.confirmed">客户已同意价格、交期和交付范围</el-checkbox></el-form-item>
     <el-form-item label="客户需求与交付范围" class="m-wide"><el-input v-model="form.requirements" type="textarea" :rows="3" maxlength="2000" show-word-limit placeholder="如：按来图逆向建模；输出 STEP；关键尺寸按客户标注；包含两轮修改。"/></el-form-item>
     <el-form-item label="客户图片 / 文件记录" class="m-wide"><el-input v-model="form.inputFiles" type="textarea" :rows="2" maxlength="2000" placeholder="记录文件名、版本、网盘链接或 NAS 路径；原始文件仍保存在你的存储中。"/></el-form-item>
     <el-form-item label="交付文件与版本" class="m-wide"><el-input v-model="form.outputFiles" type="textarea" :rows="2" maxlength="2000" placeholder="如：外壳_V2.step；交付链接；2026-09-20 已发淘宝聊天。"/></el-form-item>
     <el-form-item label="客户验收结果"><el-input v-model="form.acceptance" type="textarea" maxlength="1000" placeholder="确认日期、渠道及客户确认内容"/></el-form-item><el-form-item label="当前修改轮次"><el-input-number v-model="form.revisionCount" :min="0" :max="10000" :precision="0"/></el-form-item>
     <el-form-item label="售后问题与处理安排" class="m-wide"><el-input v-model="form.aftercare" type="textarea" :rows="3" maxlength="2000" placeholder="问题、是否属于原范围、处理方案与预计回复时间"/></el-form-item><el-form-item label="本次更新说明" class="m-wide"><el-input v-model="form.note" maxlength="1000" placeholder="例如：客户确认尺寸，约定周五交付；本次增加安装孔。"/></el-form-item>
    </el-form><p class="m-note">约定价格会同步到项目报价金额；不会修改收款记录。每次保存均保留进度与文件版本记录。</p>
   </el-tab-pane><el-tab-pane label="更新记录" name="history"><el-empty v-if="!events.length" description="尚无更新记录"/><el-timeline v-else><el-timeline-item v-for="e in events" :key="e.id" :timestamp="dateText(e.createdAt)"><strong>{{e.stage}}</strong><pre class="delivery-history">{{e.note}}</pre></el-timeline-item></el-timeline></el-tab-pane></el-tabs>
   <template #footer><el-button @click="open=false">关闭</el-button><el-button type="primary" :loading="saving" :disabled="['暂停','已取消'].includes(form.projectStatus)" @click="save">保存交付进度</el-button></template>
  </el-dialog>
 </section>
</template>
<script setup>
import {ref,computed,onMounted} from 'vue'
import {useRoute} from 'vue-router'
import {ElMessage} from 'element-plus'
import request from '../../api/request'
import '../manufacturing/manufacturing.css'
const route=useRoute(),stages=['需求确认','报价待确认','制作中','待验收','已交付','售后中','已结项']
const rows=ref([]),keyword=ref(''),stage=ref(''),onlyOverdue=ref(false),loading=ref(false),saving=ref(false),error=ref(''),open=ref(false),form=ref({}),events=ref([]),tabName=ref('form')
const overdue=r=>r.dueDate && !['已交付','已结项'].includes(r.stage) && !['暂停','已取消'].includes(r.projectStatus) && new Date(r.dueDate+'T23:59:59')<new Date()
const filtered=computed(()=>rows.value.filter(r=>(!stage.value||r.stage===stage.value)&&(!onlyOverdue.value||overdue(r))&&(r.projectName+' '+r.customerName).toLowerCase().includes(keyword.value.toLowerCase())))
const dateText=value=>new Date(value).toLocaleString('zh-CN',{hour12:false})
async function load(){loading.value=true;error.value='';try{rows.value=await request.get('/api/delivery')}catch{error.value='交付进度加载失败，请重试'}finally{loading.value=false}}
async function edit(id){try{const d=await request.get('/api/delivery/'+id);events.value=d.events||[];form.value={...d,confirmed:!!d.confirmed,agreedPrice:d.agreedPrice==null?null:Number(d.agreedPrice),note:''};tabName.value='form';open.value=true}catch{}}
async function save(){if(form.value.revisionCount==null){ElMessage.warning('请填写修改轮次');return}saving.value=true;try{const d=await request.put('/api/delivery/'+form.value.projectId,{...form.value,dueDate:form.value.dueDate||null,agreedPrice:form.value.agreedPrice??null});form.value={...d,confirmed:!!d.confirmed,agreedPrice:d.agreedPrice==null?null:Number(d.agreedPrice),note:''};events.value=d.events||[];ElMessage.success('交付进度已保存');await load()}catch{}finally{saving.value=false}}
onMounted(async()=>{await load();if(route.query.projectId)await edit(route.query.projectId)})
</script>
<style scoped>.delivery-history{white-space:pre-wrap;overflow-wrap:anywhere;font:inherit;line-height:1.8;background:#f8fafc;padding:14px;border-radius:6px}.m-tools{flex-wrap:wrap}</style>
