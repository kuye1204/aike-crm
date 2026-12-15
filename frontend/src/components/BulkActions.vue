<template>
  <div class="bulk-actions">
    <el-button @click="open(false)">批量新增</el-button>
    <el-button @click="open(true)">导入表格</el-button>
    <el-button :loading="exporting" @click="downloadExport">导出表格</el-button>
    <el-dialog v-model="visible" :title="`${schema.name}批量新增 / Excel 导入`" width="min(1200px, 96vw)" :close-on-click-modal="false" :close-on-press-escape="!busy" :show-close="!busy" append-to-body>
      <el-alert :closable="false" type="info" show-icon :title="kind==='customers'?'仅新增客户，同名客户将提示重复；每批最多 500 行。':'先新增客户，再导入项目。客户名称必须唯一；同一客户不能导入同名项目。已收金额不会自动生成收款流水。'" />
      <div class="bulk-toolbar">
        <a :href="`/templates/${kind}.xlsx`" :download="`${schema.name}导入模板.xlsx`"><el-button :disabled="busy">下载 Excel 模板</el-button></a>
        <el-button :disabled="busy" @click="fileInput.click()">选择 Excel 文件</el-button>
        <input ref="fileInput" type="file" accept=".xlsx" hidden @change="importFile" />
        <el-button :disabled="busy || rows.length>=500" @click="addRow">增加一行</el-button>
        <el-button :disabled="busy" @click="showPaste=!showPaste">从 Excel 粘贴</el-button>
        <span>{{ rows.length }} 行</span>
      </div>
      <div v-if="showPaste" class="bulk-paste">
        <el-input v-model="paste" type="textarea" :rows="4" placeholder="按模板列顺序复制，包含第一行表头，再粘贴到这里。应用后会替换下方未保存内容。" :disabled="busy" />
        <el-button :disabled="busy" @click="applyPaste">应用粘贴内容</el-button>
      </div>
      <el-alert v-if="message" :title="message" type="error" :closable="false" class="bulk-message" />
      <el-alert v-if="preview" :type="preview.errorCount?'warning':'success'" :closable="false" :title="`校验完成：${preview.validCount} 行通过，${preview.errorCount} 行需修改。${preview.errorCount?'修改后请重新校验。':'确认后将整批新增。'}`" class="bulk-message" />
      <ul v-if="preview?.errorCount" class="bulk-errors"><li v-for="(item,i) in preview.rows.filter(r=>r.errors.length)" :key="i">第 {{item.rowNumber}} 行：{{item.errors.join('；')}}</li></ul>
      <el-table :data="rows" border max-height="420" class="bulk-grid">
        <el-table-column label="表格行" width="75" fixed><template #default="{row,$index}">{{row._row || $index+2}}</template></el-table-column>
        <el-table-column v-for="f in schema.fields" :key="f.key" :label="f.label" :min-width="f.key.includes('Name')?190:165">
          <template #default="{row}">
            <el-select v-if="f.options" v-model="row[f.key]" clearable :disabled="busy" @change="invalidate" style="width:100%"><el-option v-for="o in f.options" :key="o" :label="o" :value="o" /></el-select>
            <el-input v-else v-model="row[f.key]" :aria-label="f.label" :disabled="busy" @input="invalidate" />
          </template>
        </el-table-column>
        <el-table-column label="校验结果" width="240"><template #default="{$index}"><span :class="{'bulk-error':preview?.rows[$index]?.errors.length}">{{preview?.rows[$index]?.errors.join('；') || (preview?'通过':'待校验')}}</span></template></el-table-column>
        <el-table-column label="操作" width="65" fixed="right"><template #default="{$index}"><el-button link type="danger" :disabled="busy" @click="removeRow($index)">移除</el-button></template></el-table-column>
      </el-table>
      <p class="bulk-help">* 为必填项。空白状态默认{{kind==='customers'?'“跟进中”':'“待报价”，空白金额为 0'}}。选择文件或应用粘贴内容会替换上方未保存内容。</p>
      <template #footer><el-button :disabled="busy" @click="visible=false">关闭</el-button><el-button :loading="busy" @click="validate">预览校验</el-button><el-button type="primary" :loading="saving" :disabled="busy || !preview || preview.errorCount>0" @click="save">确认新增 {{preview?.validCount || 0}} 条</el-button></template>
    </el-dialog>
  </div>
</template>
<script setup>
import {computed,ref,nextTick} from 'vue'
import {ElMessage} from 'element-plus'
import request from '../utils/request'
import {bulkSchemas,readExcel,exportExcel,parseTsv,mapTable} from '../utils/bulkTable'
const props=defineProps({kind:{type:String,required:true},filters:{type:Object,default:()=>({})}})
const emit=defineEmits(['saved'])
const schema=computed(()=>bulkSchemas[props.kind])
const visible=ref(false),rows=ref([]),preview=ref(null),busy=ref(false),saving=ref(false),exporting=ref(false),message=ref(''),fileInput=ref(),showPaste=ref(false),paste=ref('')
function invalidate(){preview.value=null;message.value=''}
function addRow(){rows.value.push(Object.fromEntries(schema.value.fields.map(f=>[f.key,''])));invalidate()}
function removeRow(i){rows.value.splice(i,1);invalidate()}
async function open(importing){visible.value=true;if(!rows.value.length)addRow();await nextTick();if(importing)fileInput.value.click()}
async function importFile(event){const file=event.target.files?.[0];event.target.value='';if(!file)return;busy.value=true;invalidate();try{rows.value=await readExcel(file,props.kind)}catch(e){message.value=e.message||'文件读取失败，请检查格式'}finally{busy.value=false}}
function applyPaste(){invalidate();try{rows.value=mapTable(parseTsv(paste.value),props.kind);showPaste.value=false}catch(e){message.value=e.message}}
function payload(){return {rows:rows.value.map((r,i)=>({...r,_row:r._row||String(i+2)}))}}
async function validate(){busy.value=true;invalidate();try{preview.value=await request.post(`/api/bulk/${props.kind}/preview`,payload(),{timeout:60000})}catch(e){message.value=e.message}finally{busy.value=false}}
async function save(){if(!preview.value||preview.value.errorCount||busy.value)return;busy.value=true;saving.value=true;try{const result=await request.post(`/api/bulk/${props.kind}/commit`,payload(),{timeout:60000});ElMessage.success(`已新增 ${result.created} 条${schema.value.name}`);visible.value=false;rows.value=[];preview.value=null;paste.value='';emit('saved')}catch(e){preview.value=null;message.value='保存未确认：'+e.message+'。请重新校验后再提交，系统会检查已存在的记录。'}finally{busy.value=false;saving.value=false}}
async function fetchAll(kind,filters={}){let all=[];for(let page=1;page<=51;page++){const data=await request.get(`/api/${kind}`,{params:{...filters,page,size:200}});if(Number(data.total)>10000)throw new Error('记录超过 10000 条，请缩小筛选范围');all.push(...data.records);if(all.length>=Number(data.total))return all;if(!data.records.length)throw new Error('数据已变化，请重试导出')}throw new Error('记录过多，请缩小筛选范围')}
async function downloadExport(){exporting.value=true;try{const filters={...props.filters};let records=await fetchAll(props.kind,filters);if(props.kind==='projects'){const customers=await fetchAll('customers');const names=new Map(customers.map(c=>[c.id,c.customerName]));records=records.map(r=>({...r,customerName:names.get(r.customerId)||''}))}await exportExcel(props.kind,records);ElMessage.success(`已导出筛选结果，共 ${records.length} 条`)}catch(e){ElMessage.error(e.message||'导出失败')}finally{exporting.value=false}}
</script>
<style scoped>
.bulk-actions,.bulk-toolbar{display:flex;align-items:center;gap:8px;flex-wrap:wrap}.bulk-actions :deep(.el-button+.el-button){margin-left:0}.bulk-toolbar{margin:18px 0}.bulk-toolbar span,.bulk-help{color:#6b7f77;font-size:13px}.bulk-grid{margin-top:14px}.bulk-error,.bulk-errors{color:#c0392b}.bulk-errors{max-height:120px;overflow:auto;padding-left:22px;font-size:13px;line-height:1.8}.bulk-message,.bulk-paste{margin:12px 0}.bulk-paste .el-button{margin-top:8px}
</style>
