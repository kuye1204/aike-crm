<template>
  <el-dialog v-model="visible" :title="`项目合同 · ${project?.projectName || ''}`" width="min(850px, 94vw)" :close-on-click-modal="!uploading" :close-on-press-escape="!uploading" :show-close="!uploading">
    <el-alert title="上传后会保存到此项目，可随时下载原件。支持 PDF、Word、JPG、PNG，单个文件最大 20MB。" type="info" :closable="false" />
    <el-form label-position="top" style="margin-top: 18px" @submit.prevent="upload">
      <el-form-item label="合同文件">
        <input ref="input" type="file" accept=".pdf,.doc,.docx,.jpg,.jpeg,.png" :disabled="uploading" aria-label="选择合同文件" @change="choose" />
      </el-form-item>
      <el-form-item label="备注（选填）"><el-input v-model="note" placeholder="例如：已签署合同、补充协议" maxlength="500" show-word-limit :disabled="uploading" /></el-form-item>
      <el-button type="primary" :disabled="!selected || loading" :loading="uploading" @click="upload">上传合同</el-button>
    </el-form>
    <el-divider />
    <el-alert v-if="loadError" title="合同列表加载失败，请重试" type="error" :closable="false"><el-button link @click="load">重新加载</el-button></el-alert>
    <el-table v-else v-loading="loading" :data="rows" empty-text="此项目还没有上传合同">
      <el-table-column prop="name" label="文件名称" min-width="180" show-overflow-tooltip />
      <el-table-column label="大小" width="95"><template #default="{row}">{{ sizeLabel(row.size) }}</template></el-table-column>
      <el-table-column prop="note" label="备注" min-width="140" show-overflow-tooltip />
      <el-table-column label="上传时间" width="165"><template #default="{row}">{{ new Date(row.createdAt).toLocaleString('zh-CN', {hour12:false}) }}</template></el-table-column>
      <el-table-column label="操作" width="80"><template #default="{row}"><el-button link type="primary" :loading="downloading===row.id" @click="download(row)">下载</el-button></template></el-table-column>
    </el-table>
  </el-dialog>
</template>
<script setup>
import { ref } from 'vue'
import axios from 'axios'
import { ElMessage } from 'element-plus'
import request from '../api/request'
const visible=ref(false), project=ref(null), rows=ref([]), selected=ref(null), note=ref(''), input=ref(null)
const loading=ref(false), uploading=ref(false), loadError=ref(false), downloading=ref(null)
const sizeLabel=n=>n<1048576?`${Math.max(1,Math.ceil(n/1024))} KB`:`${(n/1048576).toFixed(1)} MB`
function choose(event){
 const file=event.target.files?.[0]
 selected.value=null
 if(!file)return
 if(!/\.(pdf|docx?|jpe?g|png)$/i.test(file.name) || !file.size || file.size>20*1024*1024){
  ElMessage.error('请选择非空的 PDF、Word、JPG 或 PNG 文件，最大20MB');event.target.value='';return
 }
 selected.value=file
}
async function load(){
 loading.value=true;loadError.value=false
 try{rows.value=await request.get(`/api/projects/${project.value.id}/contracts`)}catch{loadError.value=true}finally{loading.value=false}
}
async function show(row){
 project.value=row;rows.value=[];selected.value=null;note.value='';if(input.value)input.value.value='';visible.value=true;await load()
}
async function upload(){
 if(!selected.value || uploading.value)return
 uploading.value=true
 try{
  const body=new FormData();body.append('file',selected.value);body.append('note',note.value)
  await request.post(`/api/projects/${project.value.id}/contracts`,body,{timeout:120000})
  ElMessage.success('合同上传成功');selected.value=null;note.value='';input.value.value='';await load()
 }catch{}finally{uploading.value=false}
}
async function download(row){
 downloading.value=row.id
 try{
  const response=await axios.get(`${request.defaults.baseURL}/api/contracts/${row.id}/download`,{responseType:'blob',timeout:120000})
  if(response.headers['content-type']?.includes('json')){const error=JSON.parse(await response.data.text());throw new Error(error.message || '下载失败')}
  const url=URL.createObjectURL(response.data), link=document.createElement('a');link.href=url;link.download=row.name;document.body.appendChild(link);link.click();link.remove();setTimeout(()=>URL.revokeObjectURL(url),60000)
 }catch(error){ElMessage.error(error.message || '合同下载失败，请重试')}finally{downloading.value=null}
}
defineExpose({show})
</script>
