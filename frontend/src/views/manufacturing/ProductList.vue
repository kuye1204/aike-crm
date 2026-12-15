<template>
 <section class="m-page" v-loading="loading">
  <div class="m-head"><div><h2>产品资料</h2><p>统一维护产品规格、参考价格与交期，用于报价和打样。</p></div><el-button type="primary" @click="edit()">新增产品</el-button></div>
  <el-alert v-if="error" :title="error" type="error" class="m-alert" :closable="false" />
  <div class="m-tools"><el-input v-model="keyword" placeholder="搜索产品编码或名称" clearable @keyup.enter="load"/><el-button @click="load">查询</el-button></div>
  <el-table :data="visibleRows" stripe><el-table-column prop="sku" label="产品编码" width="150"/><el-table-column prop="name" label="产品名称" min-width="160"/><el-table-column prop="specification" label="规格 / 材质" min-width="200" show-overflow-tooltip/><el-table-column label="参考单价（未税）" width="160"><template #default="{row}">¥ {{Number(row.referencePrice).toFixed(2)}} / {{row.unit}}</template></el-table-column><el-table-column prop="moq" label="起订量" width="90"/><el-table-column label="交期" width="90"><template #default="{row}">{{row.leadDays}} 天</template></el-table-column><el-table-column label="状态" width="90"><template #default="{row}"><el-tag :type="row.active ? 'success' : 'info'">{{row.active ? '在售' : '停用'}}</el-tag></template></el-table-column><el-table-column label="操作" width="150"><template #default="{row}"><el-button link type="primary" @click="edit(row)">编辑</el-button><el-link v-if="safeUrl(row.documentUrl)" :href="row.documentUrl" target="_blank" rel="noopener noreferrer">资料</el-link></template></el-table-column><template #empty>暂无产品，请先新增产品资料</template></el-table>
  <el-pagination v-model:current-page="page" :page-size="15" :total="rows.length" layout="total, prev, pager, next" />
  <el-dialog v-model="open" :title="form.id ? '编辑产品' : '新增产品'" width="min(760px, 95vw)" :close-on-click-modal="false">
   <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="m-form m-grid">
    <el-form-item label="产品编码" prop="sku"><el-input v-model="form.sku" maxlength="80"/></el-form-item><el-form-item label="产品名称" prop="name"><el-input v-model="form.name" maxlength="160"/></el-form-item>
    <el-form-item label="规格 / 材质 / 型号" class="m-wide"><el-input v-model="form.specification" type="textarea" maxlength="1000" show-word-limit/></el-form-item>
    <el-form-item label="单位" prop="unit"><el-input v-model="form.unit" maxlength="20" placeholder="件、套、米…"/></el-form-item><el-form-item label="参考单价（人民币，未税）" prop="referencePrice"><el-input-number v-model="form.referencePrice" :min="0" :max="99999999.99" :precision="2"/></el-form-item>
    <el-form-item label="最小起订量" prop="moq"><el-input-number v-model="form.moq" :min="1" :max="1000000" :precision="0"/></el-form-item><el-form-item label="参考交期（天）" prop="leadDays"><el-input-number v-model="form.leadDays" :min="0" :max="3650" :precision="0"/></el-form-item>
    <el-form-item label="产品资料链接" class="m-wide" prop="documentUrl"><el-input v-model="form.documentUrl" placeholder="https://…（已分享的规格书或图纸链接）" maxlength="1000"/></el-form-item>
    <el-form-item label="备注" class="m-wide"><el-input v-model="form.remark" type="textarea" maxlength="1000"/></el-form-item><el-form-item label="在售"><el-switch v-model="form.active"/></el-form-item>
   </el-form><template #footer><el-button @click="open=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存产品</el-button></template>
  </el-dialog>
 </section>
</template>
<script setup>
import {ref,computed,onMounted} from 'vue'
import {ElMessage} from 'element-plus'
import {listProducts,saveProduct} from '../../api/manufacturing'
import './manufacturing.css'
const rows=ref([]), keyword=ref(''), page=ref(1), loading=ref(false), saving=ref(false), error=ref(''), open=ref(false), form=ref({}), formRef=ref()
const visibleRows=computed(()=>rows.value.slice((page.value-1)*15,page.value*15))
const safeUrl=value=>/^https?:\/\//i.test(value || '')
const rules=Object.fromEntries(['sku','name','unit','referencePrice','moq','leadDays'].map(key=>[key,[{required:true,message:'请填写此项',trigger:'blur'}]]))
rules.documentUrl=[{validator:(_,v,cb)=>!v || safeUrl(v) ? cb() : cb(new Error('请输入 http 或 https 链接')),trigger:'blur'}]
async function load(){loading.value=true;error.value='';try{rows.value=await listProducts(keyword.value);page.value=1}catch(e){error.value='产品加载失败，请确认后端已更新并启动'}finally{loading.value=false}}
function edit(row){form.value=row?{...row,active:!!row.active}:{sku:'',name:'',specification:'',unit:'件',referencePrice:0,moq:1,leadDays:7,active:true,documentUrl:'',remark:''};open.value=true}
async function save(){if(!await formRef.value.validate().catch(()=>false))return;saving.value=true;try{await saveProduct(form.value);open.value=false;ElMessage.success('产品已保存');await load()}catch{}finally{saving.value=false}}
onMounted(load)
</script>
