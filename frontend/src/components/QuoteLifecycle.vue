<template>
  <el-dialog v-model="open" title="报价版本与收款计划" width="min(1000px, 96vw)" :close-on-click-modal="false">
    <div v-loading="loading">
      <el-alert v-if="error" :title="error" type="error" :closable="false" />
      <template v-if="quote && history && summary">
        <h3>{{ quote.quotationNo }} · {{ quote.title }}</h3>
        <el-tabs v-model="tab">
          <el-tab-pane label="报价版本" name="versions">
            <el-alert title="每次保存保留一份版本。历史报价从首次启用版本记录开始留存，更早修改无法还原。" type="info" :closable="false" />
            <el-form label-position="top" class="version-controls">
              <el-form-item label="查看版本">
                <el-select v-model="selectedVersion" style="width:100%">
                  <el-option v-for="r in history.revisions" :key="r.version" :value="r.version" :label="`V${r.version} · ${formatDate(r.createdAt)}${history.confirmation?.version === r.version ? ' · 客户已确认' : ''}`" />
                </el-select>
              </el-form-item>
            </el-form>
            <template v-if="selected">
              <p><strong>{{ selected.snapshot.quotation.title }}</strong>　价税合计：¥ {{ money(selected.snapshot.quotation.finalAmount) }}</p>
              <el-table :data="selected.snapshot.items" border max-height="280">
                <el-table-column prop="productName" label="服务 / 产品" min-width="150" />
                <el-table-column prop="specification" label="交付范围 / 规格" min-width="220" />
                <el-table-column prop="quantity" label="数量" width="90" />
                <el-table-column label="单价" width="100"><template #default="{row}">{{ money(row.unitPrice) }}</template></el-table-column>
                <el-table-column label="金额" width="110"><template #default="{row}">{{ money(row.lineAmount) }}</template></el-table-column>
                <template #empty>此历史版本没有明细，原报价金额已保留。</template>
              </el-table>
              <p>税率：{{ selected.snapshot.quotation.taxRate || 0 }}%　备注：{{ selected.snapshot.quotation.remark || '—' }}</p>
            </template>
            <el-alert v-if="history.confirmation" :title="`客户已确认 V${history.confirmation.version}：${history.confirmation.referenceNote}`" type="success" :closable="false" />
            <template v-else>
              <el-input v-model="reference" maxlength="500" placeholder="记录客户确认依据，例如：客户微信确认日期、邮件主题（本操作不会发送消息）" />
              <p class="hint">确认后锁定报价及明细。后续变更需新建报价，原报价和收款保持可查。</p>
              <el-button type="primary" :loading="saving" :disabled="selectedVersion !== latestVersion || !reference.trim()" @click="confirmVersion">记录客户确认此版本</el-button>
            </template>
          </el-tab-pane>
          <el-tab-pane label="定金 / 尾款" name="payments">
            <el-alert title="只统计关联本报价且客户、项目一致的收款。已收款和部分收款按实际金额计入；待确认、已退款、作废不计入。到账金额先抵定金，再抵尾款。" type="info" :closable="false" />
            <div class="totals"><span>报价总额 <b>¥ {{ money(summary.total) }}</b></span><span>已收 <b>¥ {{ money(summary.paid) }}</b></span><span>未收 <b>¥ {{ money(summary.outstanding) }}</b></span></div>
            <el-alert v-if="Number(summary.overpayment)>0" :title="`超收 ¥ ${money(summary.overpayment)}，请核对收款记录。`" type="warning" :closable="false" />
            <el-alert v-if="!summary.confirmed" title="请先在“报价版本”中记录客户确认，再设置收款计划。" type="warning" :closable="false" />
            <el-form v-else label-position="top" class="plan-form">
              <el-form-item label="定金金额（元）"><el-input-number v-model="plan.depositAmount" :min="0" :max="Number(summary.total)" :precision="2" :controls="false" /></el-form-item>
              <el-form-item label="定金到期日"><el-date-picker v-model="plan.depositDue" type="date" value-format="YYYY-MM-DD" /></el-form-item>
              <el-form-item label="尾款到期日"><el-date-picker v-model="plan.balanceDue" type="date" value-format="YYYY-MM-DD" /></el-form-item>
              <p>尾款金额：¥ {{ money(Number(summary.total)-Number(plan.depositAmount || 0)) }}</p>
              <el-button type="primary" :loading="saving" @click="savePlan">保存收款计划</el-button>
            </el-form>
            <el-table v-if="summary.stages" :data="summary.stages" border>
              <el-table-column prop="name" label="阶段" width="80" />
              <el-table-column label="应收"><template #default="{row}">¥ {{money(row.amount)}}</template></el-table-column>
              <el-table-column label="已收"><template #default="{row}">¥ {{money(row.paid)}}</template></el-table-column>
              <el-table-column label="未收"><template #default="{row}">¥ {{money(row.outstanding)}}</template></el-table-column>
              <el-table-column prop="dueDate" label="到期日" width="120" />
              <el-table-column label="状态" width="100"><template #default="{row}"><el-tag :type="row.status==='已逾期'?'danger':row.status==='已收齐'?'success':'warning'">{{row.status}}</el-tag></template></el-table-column>
            </el-table>
            <p class="hint">保存计划不会生成收款。请仅在实际到账后登记金额；跨报价或未关联报价的历史收款不会自动分配。</p>
            <el-button @click="receipts(false)">查看关联收款</el-button><el-button type="primary" @click="receipts(true)">登记实际到账</el-button>
          </el-tab-pane>
        </el-tabs>
      </template>
    </div>
    <template #footer><el-button :disabled="saving" @click="refresh">刷新</el-button><el-button @click="open=false">关闭</el-button></template>
  </el-dialog>
</template>
<script setup>
import {ref,computed} from 'vue'
import {useRouter} from 'vue-router'
import {ElMessage,ElMessageBox} from 'element-plus'
import request from '../api/request'
const emit=defineEmits(['changed']),router=useRouter()
const open=ref(false),loading=ref(false),saving=ref(false),error=ref(''),quote=ref(null),history=ref(null),summary=ref(null),reference=ref(''),selectedVersion=ref(null),tab=ref('versions')
const plan=ref({depositAmount:0,depositDue:'',balanceDue:'',version:0})
const latestVersion=computed(()=>history.value?.revisions[0]?.version)
const selected=computed(()=>history.value?.revisions.find(r=>r.version===selectedVersion.value))
const money=v=>Number(v||0).toFixed(2),formatDate=v=>String(v||'').replace('T',' ')
let requestId=0
async function refresh(){
 if(!quote.value)return
 const current=++requestId,id=quote.value.id;loading.value=true;error.value=''
 try{
  const [h,s]=await Promise.all([request.get(`/api/quotations/${id}/versions`),request.get(`/api/quotations/${id}/payment-plan`)])
  if(current!==requestId)return
  history.value=h;summary.value=s;selectedVersion.value=h.revisions[0]?.version
  plan.value=s.plan?{...s.plan,depositAmount:Number(s.plan.depositAmount)}:{depositAmount:0,depositDue:'',balanceDue:'',version:0}
 }catch(e){if(current===requestId)error.value=e.message||'加载失败，请重试'}finally{if(current===requestId)loading.value=false}
}
async function show(row){quote.value=row;history.value=null;summary.value=null;reference.value='';tab.value='versions';open.value=true;await refresh()}
async function confirmVersion(){
 if(saving.value)return
 try{await ElMessageBox.confirm(`确认已获得客户同意，锁定 V${selectedVersion.value}？确认后该报价不能再编辑。`,'记录客户确认',{type:'warning'})}catch{return}
 saving.value=true
 try{await request.post(`/api/quotations/${quote.value.id}/confirm-version`,{version:selectedVersion.value,referenceNote:reference.value});ElMessage.success('客户确认已记录');await refresh();emit('changed')}catch{}finally{saving.value=false}
}
async function savePlan(){
 if(saving.value)return
 if(plan.value.depositAmount==null||!plan.value.depositDue||!plan.value.balanceDue){ElMessage.warning('请填写定金金额和两个到期日');return}
 if(plan.value.balanceDue<plan.value.depositDue){ElMessage.warning('尾款到期日不能早于定金到期日');return}
 saving.value=true
 try{await request.put(`/api/quotations/${quote.value.id}/payment-plan`,plan.value);ElMessage.success('收款计划已保存');await refresh()}catch{}finally{saving.value=false}
}
function receipts(create){open.value=false;router.push({path:'/payments',query:{quotationId:quote.value.id,...(create?{create:'1'}:{})}})}
defineExpose({show})
</script>
<style scoped>
.version-controls{margin-top:18px}.hint{font-size:12px;color:#748078;line-height:1.8}.totals{display:flex;gap:28px;flex-wrap:wrap;padding:24px 0}.totals b{display:block;font-size:22px;margin-top:8px;color:#245d53}.plan-form{display:flex;align-items:flex-start;flex-wrap:wrap;gap:16px;margin:20px 0}.plan-form .el-form-item{margin:0}.plan-form p{width:100%;margin:0}.plan-form .el-button{margin-bottom:12px}h3{margin-top:0}.el-alert{margin-bottom:12px}
</style>
