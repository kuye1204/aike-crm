<template>
 <section class="m-page" v-loading="loading">
  <div class="m-head"><div><h2>打样跟踪</h2><p>从打样要求到寄样、客户反馈，记录每次样品进展。</p></div><el-button type="primary" :disabled="!!error" @click="edit()">新建打样单</el-button></div>
  <el-alert v-if="error" :title="error" type="error" :closable="false" class="m-alert"/>
  <div class="m-state"><span v-for="s in statuses" :key="s">{{s}} · {{rows.filter(r=>r.status===s).length}}</span></div>
  <div class="m-tools"><el-select v-model="status" placeholder="全部状态" clearable><el-option v-for="s in statuses" :key="s" :value="s" :label="s"/></el-select><el-button @click="load">刷新</el-button></div>
  <el-table :data="filtered" stripe><el-table-column prop="sampleNo" label="打样单号" min-width="200"/><el-table-column prop="customerName" label="客户" min-width="120"/><el-table-column prop="productName" label="产品" min-width="150"/><el-table-column prop="quantity" label="数量" width="70"/><el-table-column label="预计完成" width="150"><template #default="{row}">{{row.dueDate || '未安排'}} <el-tag v-if="overdue(row)" type="danger" size="small">逾期</el-tag></template></el-table-column><el-table-column label="状态" width="110"><template #default="{row}"><el-tag :type="row.status==='已确认'?'success':'primary'">{{row.status}}</el-tag></template></el-table-column><el-table-column prop="trackingNo" label="寄样单号" min-width="140"/><el-table-column prop="feedback" label="客户反馈" min-width="160" show-overflow-tooltip/><el-table-column label="操作" width="110"><template #default="{row}"><el-button link type="primary" @click="edit(row)">更新进展</el-button></template></el-table-column><template #empty>暂无打样记录</template></el-table>
  <el-dialog v-model="open" :title="form.id?'更新打样进展':'新建打样单'" width="min(820px, 95vw)" :close-on-click-modal="false"><el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="m-form m-grid">
   <el-form-item label="客户" prop="customerId"><el-select v-model="form.customerId" filterable @change="form.projectId=null;form.quotationId=null"><el-option v-for="c in customers" :key="c.id" :value="c.id" :label="c.customerName"/></el-select></el-form-item>
   <el-form-item label="项目" prop="projectId"><el-select v-model="form.projectId" filterable @change="form.quotationId=null"><el-option v-for="p in projectOptions" :key="p.id" :value="p.id" :label="p.projectName"/></el-select></el-form-item>
   <el-form-item label="产品" prop="productId"><el-select v-model="form.productId" filterable><el-option v-for="p in products" :key="p.id" :value="p.id" :label="p.sku+' · '+p.name"/></el-select></el-form-item>
   <el-form-item label="关联报价（选填，产品须在报价明细中）"><el-select v-model="form.quotationId" clearable filterable @clear="form.quotationId=null"><el-option v-for="q in quoteOptions" :key="q.id" :value="q.id" :label="q.quotationNo+' · '+q.title"/></el-select></el-form-item>
   <el-form-item label="样品数量" prop="quantity"><el-input-number v-model="form.quantity" :min="1" :max="1000000" :precision="0"/></el-form-item><el-form-item label="状态" prop="status"><el-select v-model="form.status"><el-option v-for="s in statuses" :key="s" :value="s" :label="s"/></el-select></el-form-item>
   <el-form-item label="预计完成日期"><el-date-picker v-model="form.dueDate" value-format="YYYY-MM-DD" @clear="form.dueDate=null"/></el-form-item><el-form-item label="实际寄出日期"><el-date-picker v-model="form.sentDate" value-format="YYYY-MM-DD" @clear="form.sentDate=null"/></el-form-item>
   <el-form-item label="快递公司 / 交付方式"><el-input v-model="form.courier" maxlength="100"/></el-form-item><el-form-item label="快递单号 / 交接编号"><el-input v-model="form.trackingNo" maxlength="100"/></el-form-item>
   <el-form-item label="打样要求" class="m-wide"><el-input v-model="form.requirement" type="textarea" maxlength="1000" show-word-limit placeholder="尺寸、材质、颜色、工艺、验收要求…"/></el-form-item><el-form-item label="客户反馈" class="m-wide"><el-input v-model="form.feedback" type="textarea" maxlength="1000" show-word-limit placeholder="确认结果或需要修改的内容"/></el-form-item>
  </el-form><p class="m-note">已寄样 / 已确认需填写寄出日期、交付方式和编号；已确认 / 需修改需填写反馈。</p><template #footer><el-button @click="open=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存进展</el-button></template></el-dialog>
 </section>
</template>
<script setup>
import {ref,computed,onMounted} from 'vue'
import {ElMessage} from 'element-plus'
import {getCustomerList} from '../../api/customer'
import {getProjectList} from '../../api/project'
import {getQuotationList} from '../../api/quotation'
import {allPages,listProducts,listSamples,saveSample} from '../../api/manufacturing'
import './manufacturing.css'
const statuses=['待打样','打样中','已寄样','已确认','需修改']
const rows=ref([]),customers=ref([]),projects=ref([]),products=ref([]),quotes=ref([]),status=ref(''),loading=ref(false),saving=ref(false),error=ref(''),open=ref(false),formRef=ref(),form=ref({})
const rules=Object.fromEntries(['customerId','projectId','productId','quantity','status'].map(k=>[k,[{required:true,message:'请填写此项',trigger:'change'}]]))
const filtered=computed(()=>rows.value.filter(r=>!status.value||r.status===status.value))
const projectOptions=computed(()=>projects.value.filter(p=>p.customerId===form.value.customerId))
const quoteOptions=computed(()=>quotes.value.filter(q=>q.customerId===form.value.customerId&&q.projectId===form.value.projectId))
const overdue=row=>row.dueDate && ['待打样','打样中','需修改'].includes(row.status) && new Date(row.dueDate+'T23:59:59') < new Date()
async function load(){loading.value=true;error.value='';try{[rows.value,customers.value,projects.value,products.value,quotes.value]=await Promise.all([listSamples(),allPages(getCustomerList),allPages(getProjectList),listProducts(),allPages(getQuotationList)])}catch{error.value='打样资料加载失败，请确认后端已更新并启动'}finally{loading.value=false}}
function edit(row){form.value=row?{...row}:{customerId:null,projectId:null,productId:null,quotationId:null,quantity:1,status:'待打样',dueDate:null,sentDate:null,courier:'',trackingNo:'',requirement:'',feedback:''};open.value=true}
async function save(){if(!await formRef.value.validate().catch(()=>false))return;saving.value=true;try{await saveSample({...form.value,quotationId:form.value.quotationId||null,dueDate:form.value.dueDate||null,sentDate:form.value.sentDate||null});open.value=false;ElMessage.success('打样进展已保存');await load()}catch{}finally{saving.value=false}}
onMounted(load)
</script>
