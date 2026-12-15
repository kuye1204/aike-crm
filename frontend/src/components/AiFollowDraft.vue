<template>
  <section class="ai-draft">
    <div class="ai-heading"><strong>聊天记录整理</strong><span>本地 AI · 生成后请核对</span></div>
    <el-input v-model="text" type="textarea" :rows="4" maxlength="6000" show-word-limit
      :disabled="busy" placeholder="粘贴客户聊天记录，提取摘要、需求、顾虑和待办" @input="draft = null" />
    <el-button class="ai-generate" :loading="busy" :disabled="!text.trim()" @click="generate">{{ busy ? '正在整理，请稍候' : '生成跟进草稿' }}</el-button>
    <p v-if="error" role="alert" class="ai-error">{{ error }}</p>
    <div v-if="draft" class="ai-result">
      <strong>摘要</strong><p>{{ draft.summary }}</p>
      <template v-for="part in sections" :key="part.key">
        <strong>{{ part.label }}</strong>
        <ul v-if="draft[part.key].length"><li v-for="(item, index) in draft[part.key]" :key="index">{{ item }}</li></ul>
        <p v-else class="ai-muted">原文未提及</p>
      </template>
      <el-button type="primary" plain @click="apply">核对后填入跟进内容</el-button>
      <p class="ai-muted">仅填入表单；客户、跟进结果和时间请自行确认，点击保存后才会入库。</p>
    </div>
  </section>
</template>

<script setup>
import { ref, onUnmounted } from 'vue'
import { ElMessageBox } from 'element-plus'
const props = defineProps({ content: { type: String, default: '' } })
const emit = defineEmits(['apply'])
const text = ref(''), draft = ref(null), error = ref(''), busy = ref(false)
const sections = [{ key: 'needs', label: '客户需求' }, { key: 'concerns', label: '客户顾虑' }, { key: 'todos', label: '待办事项' }]
let controller
onUnmounted(() => controller?.abort())
async function generate() {
  if (busy.value || !text.value.trim()) return
  busy.value = true; error.value = ''; draft.value = null
  controller = new AbortController()
  const timer = setTimeout(() => controller?.abort(), 190000)
  try {
    const response = await fetch('/api/api/ai/follow-draft', { method: 'POST',
      headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ text: text.value }), signal: controller.signal })
    const result = await response.json()
    if (!response.ok || result.code !== 200) throw new Error(result.message || '生成失败，请稍后重试')
    draft.value = result.data
  } catch (e) { error.value = e.name === 'AbortError' ? '生成已超时或取消，请重试' : e.message }
  finally { clearTimeout(timer); busy.value = false }
}
async function apply() {
  if (props.content.trim()) {
    try { await ElMessageBox.confirm('将用已核对的草稿替换当前跟进内容，是否继续？', '替换跟进内容', { type: 'warning' }) }
    catch { return }
  }
  const result = [draft.value.summary]
  for (const section of sections) if (draft.value[section.key].length)
    result.push(section.label + '：\n' + draft.value[section.key].map(item => '• ' + item).join('\n'))
  emit('apply', result.join('\n\n'))
}
</script>

<style scoped>
.ai-draft { background: #f5f8fc; border: 1px solid #dce5ef; border-radius: 8px; padding: 16px; margin-bottom: 20px; }
.ai-heading { display: flex; justify-content: space-between; margin-bottom: 12px; gap: 12px; }
.ai-heading span, .ai-muted { color: #68788b; font-size: 12px; }
.ai-generate { margin-top: 12px; }
.ai-error { color: #c33; }
.ai-result { margin-top: 16px; line-height: 1.7; }
.ai-result p, .ai-result ul { margin: 5px 0 12px; white-space: pre-wrap; overflow-wrap: anywhere; }
</style>
