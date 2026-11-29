<script setup>
import {
  computed,
  ref,
} from 'vue'

import { aiApi } from '@/api/ai.api'
import { getApiErrorMessage } from '@/api/error'
import { articlesApi } from '@/api/articles.api'
import { saveBlobResponse } from '@/utils/fileDownload'

import {
  UiAlert,
  UiButton,
  UiCheckbox,
  UiFileInput,
  UiTextarea,
} from '@/components/ui'

import ArticleMarkdown from '@/components/articles/ArticleMarkdown.vue'

import { useAiJob } from '@/composables/ai/useAiJob'
import { useAiStatus } from '@/composables/ai/useAiStatus'

const props = defineProps({
  modelValue: { type: String, default: '' },
  articleId: { type: [Number, String], default: null },
  // Текст статьи, сохранённый на сервере: выгружается в Word/PDF именно он.
  savedBody: { type: String, default: '' },
  disabled: { type: Boolean, default: false },
  error: { type: String, default: '' },
})

const emit = defineEmits(['update:modelValue', 'materials-changed', 'attach-scans'])

const exporting = ref('')
const exportError = ref('')
const canExport = computed(() => Boolean(props.articleId && String(props.savedBody ?? '').trim()))
const unsavedChanges = computed(() => String(props.modelValue ?? '').trim() !== String(props.savedBody ?? '').trim())

async function exportText(format, toMaterials) {
  if (exporting.value || !canExport.value) {
    return
  }

  exporting.value = `${format}-${toMaterials ? 'material' : 'file'}`
  exportError.value = ''

  try {
    if (toMaterials) {
      await articlesApi.saveTextAsMaterial(props.articleId, format)
      emit('materials-changed')
    } else {
      saveBlobResponse(await articlesApi.exportText(props.articleId, format), `article.${format}`)
    }
  } catch (requestError) {
    exportError.value = getApiErrorMessage(requestError, 'Не удалось подготовить файл.')
  } finally {
    exporting.value = ''
  }
}

const { aiStatus } = useAiStatus()
const scanJob = useAiJob()

const preview = ref(false)
const scanOpen = ref(false)
const scanFiles = ref([])
const scanInputKey = ref(0)
const attachOriginals = ref(true)
const recognized = ref('')

const scanAvailable = computed(() => Boolean(aiStatus.value?.articleScan))
const hasBody = computed(() => Boolean(String(props.modelValue ?? '').trim()))

function toggleScan() {
  scanOpen.value = !scanOpen.value
  if (!scanOpen.value) {
    resetScan()
  }
}

function resetScan() {
  scanJob.reset()
  scanFiles.value = []
  scanInputKey.value++
  recognized.value = ''
}

async function startScan() {
  if (!scanFiles.value.length || scanJob.busy.value) {
    return
  }

  recognized.value = ''
  const done = await scanJob.track(
    // Сканы прикрепляются к материалам при сохранении статьи, а не при распознавании.
    aiApi.scanArticle(scanFiles.value, {
      articleId: props.articleId ? Number(props.articleId) : null,
      attachOriginals: false,
    })
  )

  if (done) {
    recognized.value = String(done.result?.markdown ?? '').trim()
  }
}

function insertRecognized(mode) {
  const current = String(props.modelValue ?? '').trim()
  const next = mode === 'append' && current
    ? `${current}\n\n${recognized.value}`
    : recognized.value
  emit('update:modelValue', next)
  if (attachOriginals.value && scanFiles.value.length) {
    emit('attach-scans', [...scanFiles.value])
  }
  scanOpen.value = false
  resetScan()
}
</script>

<template>
  <section class="mentor-article-form-section article-body-editor">
    <div class="mentor-article-form-section__heading">
      <span class="mentor-muted">Текст статьи</span>
      <div class="article-body-editor__tools">
        <UiButton
          variant="ghost"
          size="sm"
          :icon="preview ? 'pi pi-pencil' : 'pi pi-eye'"
          :label="preview ? 'Редактировать' : 'Просмотр'"
          :disabled="!hasBody && !preview"
          @click="preview = !preview"
        />
        <UiButton
          v-if="scanAvailable"
          variant="ghost"
          size="sm"
          icon="pi pi-camera"
          :label="scanOpen ? 'Скрыть распознавание' : 'Распознать скан'"
          :disabled="disabled"
          @click="toggleScan"
        />
      </div>
    </div>

    <div
      v-if="scanOpen"
      class="article-body-editor__scan"
    >
      <UiFileInput
        :key="scanInputKey"
        label="Фото страниц или PDF"
        accept="image/jpeg,image/png,application/pdf"
        multiple
        :disabled="scanJob.busy.value"
        @files-change="scanFiles = $event"
      />

      <UiCheckbox
        v-model="attachOriginals"
        label="Прикрепить сканы к материалам статьи"
        :disabled="scanJob.busy.value"
      />

      <div class="article-body-editor__scan-actions">
        <UiButton
          variant="primary"
          size="sm"
          icon="pi pi-sparkles"
          label="Распознать"
          :loading="scanJob.busy.value"
          :loading-text="scanJob.progress.value || 'Распознаю…'"
          :disabled="!scanFiles.length"
          @click="startScan"
        />
        <span
          v-if="scanFiles.length && !scanJob.busy.value"
          class="mentor-muted"
        >Файлов: {{ scanFiles.length }}</span>
      </div>

      <UiAlert
        v-if="scanJob.error.value"
        variant="danger"
        :message="scanJob.error.value"
      />

      <template v-if="recognized">
        <div class="article-body-editor__recognized">
          <ArticleMarkdown :source="recognized" />
        </div>
        <div class="article-body-editor__scan-actions">
          <UiButton
            variant="primary"
            size="sm"
            :label="hasBody ? 'Заменить текст статьи' : 'Вставить в текст статьи'"
            @click="insertRecognized('replace')"
          />
          <UiButton
            v-if="hasBody"
            variant="secondary"
            size="sm"
            label="Добавить в конец"
            @click="insertRecognized('append')"
          />
        </div>
      </template>
    </div>

    <div
      v-if="canExport"
      class="article-body-editor__export"
    >
      <span class="mentor-muted">Скачать</span>
      <UiButton
        v-for="format in ['docx', 'pdf']"
        :key="`file-${format}`"
        variant="ghost"
        size="sm"
        icon="pi pi-download"
        :label="format.toUpperCase()"
        :loading="exporting === `${format}-file`"
        :disabled="Boolean(exporting)"
        @click="exportText(format, false)"
      />
      <span class="mentor-muted">В материалы</span>
      <UiButton
        v-for="format in ['docx', 'pdf']"
        :key="`material-${format}`"
        variant="ghost"
        size="sm"
        icon="pi pi-paperclip"
        :label="format.toUpperCase()"
        :loading="exporting === `${format}-material`"
        :disabled="Boolean(exporting)"
        @click="exportText(format, true)"
      />
      <span
        v-if="unsavedChanges"
        class="mentor-muted"
      >выгружается сохранённая версия</span>
    </div>

    <UiAlert
      v-if="exportError"
      variant="danger"
      :message="exportError"
    />

    <div
      v-if="preview"
      class="article-body-editor__preview"
    >
      <ArticleMarkdown :source="modelValue" />
    </div>

    <UiTextarea
      v-else
      :model-value="modelValue"
      class="article-body-editor__input"
      label="Markdown"
      hint="## Заголовок, - пункт списка, **жирный**, *курсив*, таблицы через |"
      :rows="10"
      auto-resize
      :error="error"
      :disabled="disabled"
      @update:model-value="emit('update:modelValue', $event)"
    />
  </section>
</template>

<style scoped>
.mentor-article-form-section__heading {
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.article-body-editor__tools,
.article-body-editor__export,
.article-body-editor__scan-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.article-body-editor__scan {
  padding: 12px;
  display: grid;
  gap: 12px;
  background: var(--st-surface);
  border: 1px dashed var(--st-border);
  border-radius: 10px;
}

.article-body-editor__recognized,
.article-body-editor__preview {
  max-height: 420px;
  padding: 14px;
  overflow-y: auto;
  background: var(--st-surface);
  border: 1px solid var(--st-border);
  border-radius: 10px;
}

.article-body-editor__input :deep(textarea) {
  font-family: var(--st-font-mono);
  font-size: 13px;
}
</style>
