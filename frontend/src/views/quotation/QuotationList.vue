<template>
 <section class="m-page" v-loading="loading">
  <QuoteLifecycle ref="lifecycleRef" @changed="load"/>
  <div class="m-head"><div><h2>报价管理</h2><p>逆向抄数、外观与结构设计可直接按项报价，也可添加实物产品。</p></div><el-button type="primary" :disabled="!!error" @click="edit()">新增报价</el-button></div>
  <el-alert v-if="error" :title="error" type="error" :closable="false" class="m-alert"/>
  <div class="m-tools"><el-input v-model="search" placeholder="搜索报价单号或标题" clearable/><el-button @click="load">刷新</el-button></div>
  <el-table :data="filtered" stripe><el-table-column prop="quotationNo" label="报价单号" min-width="220"/><el-table-column prop="title" label="标题" min-width="160"/><el-table-column label="客户" min-width="130"><template #default="{row}">{{customerName(row.customerId)}}</template></el-table-column><el-table-column label="价税合计" width="140"><template #default="{row}">¥ {{money(row.finalAmount)}}</template></el-table-column><el-table-column prop="status" label="状态" width="100"/><el-table-column label="操作" width="290"><template #default="{row}"><el-button link type="primary" @click="edit(row)">查看 / 编辑</el-button><el-button link @click="printQuote(row)">打印</el-button><el-button link type="primary" @click="lifecycleRef.show(row)">版本 / 收款计划</el-button></template></el-table-column><template #empty>暂无报价，可直接添加设计服务创建报价</template></el-table>
  <el-dialog v-model="open" :title="form.id ? '查看 / 编辑报价' : '新增报价'" width="min(1100px, 96vw)" :close-on-click-modal="false">
   <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="m-form m-grid">
    <el-form-item label="客户" prop="customerId"><el-select v-model="form.customerId" filterable :disabled="!!form.id" @change="form.projectId=null"><el-option v-for="c in customers" :key="c.id" :value="c.id" :label="c.customerName"/></el-select></el-form-item>
    <el-form-item label="所属项目" prop="projectId"><el-select v-model="form.projectId" filterable :disabled="!!form.id"><el-option v-for="p in projectOptions" :key="p.id" :value="p.id" :label="p.projectName"/></el-select></el-form-item>
    <el-form-item label="报价标题" prop="title"><el-input v-model="form.title" maxlength="200"/></el-form-item><el-form-item label="报价状态" prop="status"><el-select v-model="form.status"><el-option v-for="s in statuses" :key="s" :value="s" :label="s"/></el-select></el-form-item>
   </el-form>
   <el-alert v-if="legacy" title="此历史报价没有明细。若要保存新版，请补充服务或产品并核对金额；取消可保留原报价。" type="warning" :closable="false" class="m-alert"/>
   <el-table :data="form.items" border><el-table-column label="服务 / 产品与交付范围" min-width="240"><template #default="{row}"><template v-if="!row.isProduct"><el-input v-model="row.productName" placeholder="逆向抄数 / 外观设计 / 结构设计" maxlength="160"/><el-input v-model="row.specification" placeholder="交付格式、精度、包含修改次数等" maxlength="1000" style="margin-top:8px"/></template><el-select v-else v-model="row.productId" filterable placeholder="选择产品" @change="pick(row)"><el-option v-for="p in availableProducts(row.productId)" :key="p.id" :label="p.sku+' · '+p.name" :value="p.id"/></el-select><div v-if="row.isProduct" class="m-note">{{row.specification || '—'}}</div></template></el-table-column><el-table-column label="数量" width="175"><template #default="{row}"><el-input-number v-model="row.quantity" :min="0.001" :max="999999" :precision="3" :controls="false" style="width:145px"/></template></el-table-column><el-table-column label="未税单价（元）" width="175"><template #default="{row}"><el-input-number v-model="row.unitPrice" :min="0" :max="99999999.99" :precision="2" :controls="false" style="width:145px"/></template></el-table-column><el-table-column label="金额" width="120"><template #default="{row}">{{money(lineTotal(row))}}</template></el-table-column><el-table-column width="70"><template #default="{ $index }"><el-button link type="danger" @click="form.items.splice($index,1)">移除</el-button></template></el-table-column></el-table>
   <el-button style="margin-top:12px" @click="addLine(false)">＋ 添加设计服务</el-button><el-button style="margin-top:12px" @click="addLine(true)">＋ 添加实物产品</el-button><p class="m-note">设计服务默认按项计价；实物产品数量需达到起订量。价格均为人民币未税价；保存时由后端核算金额。已有收款或打样的报价请新建报价。</p>
   <el-form label-position="top" class="m-form m-grid"><el-form-item label="税率（%）"><el-input-number v-model="form.taxRate" :min="0" :max="100" :precision="2"/></el-form-item><el-form-item label="备注"><el-input v-model="form.remark" maxlength="500"/></el-form-item></el-form>
   <div class="m-summary"><span>未税合计 ¥ {{money(subtotal)}}</span><span>税额 ¥ {{money(tax)}}</span><strong>价税合计 ¥ {{money(subtotal+tax)}}</strong></div>
   <template #footer><el-button @click="open=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存报价</el-button></template>
  </el-dialog>
  <article v-if="printed" class="m-print"><h1>设计服务 / 产品报价单</h1><p>{{printed.quotationNo}} · {{printed.title}}</p><p>客户：{{customerName(printed.customerId)}}　币种：人民币</p><table><thead><tr><th>产品</th><th>规格</th><th>数量</th><th>单位</th><th>未税单价</th><th>金额</th></tr></thead><tbody><tr v-for="i in printed.items" :key="i.id"><td>{{i.sku}} {{i.productName}}</td><td>{{i.specification}}</td><td>{{i.quantity}}</td><td>{{i.unit}}</td><td>{{money(i.unitPrice)}}</td><td>{{money(i.lineAmount)}}</td></tr></tbody></table><p v-if="!printed.items.length">此历史报价没有产品明细。</p><p>未税金额：¥ {{money(printed.amount)}}　税率：{{printed.taxRate}}%　价税合计：¥ {{money(printed.finalAmount)}}</p><p>备注：{{printed.remark}}</p></article>
 </section>
</template>
<script setup>
import {ref,computed,onMounted,nextTick} from 'vue'
import {ElMessage} from 'element-plus'
import request from '../../api/request'
import QuoteLifecycle from '../../components/QuoteLifecycle.vue'
const lifecycleRef=ref()
import {getCustomerList} from '../../api/customer'
import {getProjectList} from '../../api/project'
import {getQuotationList} from '../../api/quotation'
import {allPages,listProducts,quoteItems,saveQuote} from '../../api/manufacturing'
import '../manufacturing/manufacturing.css'
const rows=ref([]),customers=ref([]),projects=ref([]),products=ref([]),search=ref(''),loading=ref(false),saving=ref(false),error=ref(''),open=ref(false),legacy=ref(false),printed=ref(null),formRef=ref()
const statuses=['草稿','已发送','已接受','已拒绝']
const fresh=()=>({customerId:null,projectId:null,title:'',taxRate:0,status:'草稿',remark:'',items:[]})
const form=ref(fresh())
const rules=Object.fromEntries(['customerId','projectId','title','status'].map(k=>[k,[{required:true,message:'请填写此项',trigger:'change'}]]))
const filtered=computed(()=>rows.value.filter(r=>(r.quotationNo+' '+r.title).toLowerCase().includes(search.value.toLowerCase())))
const projectOptions=computed(()=>projects.value.filter(p=>p.customerId===form.value.customerId))
const money=v=>Number(v||0).toFixed(2), round=v=>Math.round((v+Number.EPSILON)*100)/100
const lineTotal=r=>round(Number(r.quantity||0)*Number(r.unitPrice||0))
const subtotal=computed(()=>round(form.value.items.reduce((sum,r)=>sum+lineTotal(r),0)))
const tax=computed(()=>round(subtotal.value*Number(form.value.taxRate||0)/100))
const customerName=id=>customers.value.find(c=>c.id===id)?.customerName || '客户 #'+id
const availableProducts=id=>products.value.filter(p=>p.active || p.id===id)
function addLine(isProduct=false){form.value.items.push({isProduct,productId:null,productName:'',unit:'项',quantity:1,unitPrice:0,specification:''})}
function pick(row){const p=products.value.find(p=>p.id===row.productId);if(p){row.quantity=p.moq;row.unitPrice=Number(p.referencePrice);row.specification=p.specification}}
async function load(){loading.value=true;error.value='';try{[rows.value,customers.value,projects.value,products.value]=await Promise.all([allPages(getQuotationList),allPages(getCustomerList),allPages(getProjectList),listProducts()])}catch{error.value='报价资料加载失败，请确认后端已更新并启动'}finally{loading.value=false}}
async function edit(row){try{if(row){const h=await request.get(`/api/quotations/${row.id}/versions`);if(h.confirmation){ElMessage.info('此报价已确认，打开已锁定的版本');await lifecycleRef.value.show(row);return}}const items=row?await quoteItems(row.id):[];legacy.value=!!row&&!items.length;form.value=row?{...row,taxRate:Number(row.taxRate||0),status:statuses.includes(row.status)?row.status:'草稿',items:items.map(i=>({...i,isProduct:!!i.productId,quantity:Number(i.quantity),unitPrice:Number(i.unitPrice)}))}:fresh();if(!form.value.items.length)addLine();open.value=true}catch{}}
async function save(){if(!await formRef.value.validate().catch(()=>false))return;if(!form.value.items.length||form.value.items.some(r=>(r.isProduct?!r.productId:!r.productName?.trim())||!r.quantity||r.unitPrice==null)){ElMessage.warning('请完整填写至少一条服务或产品明细');return}if(form.value.taxRate==null){ElMessage.warning('请填写税率');return}saving.value=true;try{await saveQuote(form.value);open.value=false;ElMessage.success('报价已保存');await load()}catch{}finally{saving.value=false}}
async function printQuote(row){try{printed.value={...row,items:await quoteItems(row.id)};await nextTick();window.print()}catch{}}
onMounted(load)
</script>
