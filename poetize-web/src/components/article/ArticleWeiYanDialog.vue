<template>
  <el-dialog
    title="微言"
    :modal="true"
    :model-value="modelValue"
    width="40%"
    :append-to-body="true"
    :close-on-click-modal="false"
    destroy-on-close
    center
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div>
      <div style="margin-bottom: 5px">
        Date：
        <el-date-picker
          :model-value="newsTime"
          type="datetime"
          value-format="YYYY-MM-DD HH:mm:ss"
          placeholder="Select date and time"
          @update:model-value="emit('update:newsTime', $event)"
        >
        </el-date-picker>
      </div>
      <commentBox :disableGraffiti="true" :disable-ai-mention="true" @submitComment="emit('submit-comment', $event)">
      </commentBox>
    </div>
  </el-dialog>
</template>

<script setup>
import { defineAsyncComponent, onMounted } from 'vue'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false,
  },
  newsTime: {
    type: [String, Date],
    default: '',
  },
})

const emit = defineEmits(['update:modelValue', 'update:newsTime', 'submit-comment'])

const commentBox = defineAsyncComponent(() => import('../comment/commentBox'))

const pad = (value) => String(value).padStart(2, '0')

// 弹窗打开时默认填入当前时间，避免用户每次手动选择
onMounted(() => {
  if (!props.newsTime) {
    const now = new Date()
    emit(
      'update:newsTime',
      `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ` +
        `${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`
    )
  }
})
</script>
