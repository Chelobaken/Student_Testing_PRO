<script setup>
import { ref } from 'vue'

import {
  UiAlert,
  UiButton,
  UiCheckbox,
  UiDrawer,
  UiEmptyState,
  UiInput,
  UiSelect,
  UiTextarea,
} from '@/components/ui'

import ArticleBodyEditor from '@/components/mentor/ArticleBodyEditor.vue'
import ArticleMaterialsManager from '@/components/mentor/ArticleMaterialsManager.vue'

import {
  apiFieldError,
} from '@/utils/apiErrorPresentation'

import {
  focusFirstInvalidField as focusInvalidField,
} from '@/utils/formErrorLifecycle'

// The parent owns the reactive form, dirty-state, save flow and API requests.
// This component edits its existing form object and emits user intent only.
defineProps({
  open: { type: Boolean, default: false },
  title: { type: String, default: '' },
  form: { type: Object, required: true },
  isCreate: { type: Boolean, default: false },
  saving: { type: Boolean, default: false },
  formError: { type: String, default: '' },
  formFieldErrors: { type: Object, default: () => ({}) },
  availableAssessments: { type: Array, default: () => [] },
  // Версии курса навыка: [{ value, label }], первая — «Без версии» (value 0).
  courseVersionOptions: { type: Array, default: () => [] },
  materials: { type: Array, default: () => [] },
  pendingFiles: { type: Array, default: () => [] },
  fileInputKey: { type: Number, default: 0 },
  loadingMaterials: { type: Boolean, default: false },
  deletingMaterialId: { type: [Number, String], default: null },
  savedBody: { type: String, default: '' },
})

const emit = defineEmits([
  'update:open',
  'dismiss-error',
  'field-change',
  'files-change',
  'remove-pending-file',
  'download-material',
  'request-delete-material',
  'materials-changed',
  'attach-scans',
  'close',
  'save',
])

const formElement = ref(null)

async function focusFirstInvalidField() {
  return focusInvalidField(
    formElement.value
  )
}

defineExpose({
  focusFirstInvalidField,
})
</script>

<template>
  <UiDrawer
      :model-value="open"
      :title="title"
      width="46rem"
      @update:model-value="emit('update:open', $event)"
    >
      <div
        ref="formElement"
        class="mentor-stack mentor-article-drawer"
      >
        <UiAlert
          v-if="formError"
          variant="danger"
          :message="formError"
          closable
          @close="emit('dismiss-error')"
        />

        <section class="mentor-article-form-section">
          <div class="mentor-article-form-section__heading">
            <span class="mentor-muted">Основные данные</span>
            <strong>
              {{ isCreate ? 'Новая статья' : (form.title || 'Статья без названия') }}
            </strong>
          </div>

          <UiInput
            v-model="form.title"
            :error="apiFieldError({ fieldErrors: formFieldErrors }, 'title')"
            label="Название"
            maxlength="200"
            required
            @update:model-value="emit('field-change', 'title')"
          />

          <UiTextarea
            v-model="form.description"
            :error="apiFieldError({ fieldErrors: formFieldErrors }, 'description')"
            label="Описание"
            maxlength="2000"
            @update:model-value="emit('field-change', 'description')"
          />

          <UiCheckbox
            v-model="form.publicVisible"
            label="Публиковать статью для сотрудников"
          />

          <UiSelect
            v-if="courseVersionOptions.length > 1"
            v-model="form.courseVersionId"
            label="Версия курса"
            :options="courseVersionOptions"
            hint="Команда, которой администратор выдал версию в нагрузке наставников, видит только статьи этой версии (если ей не назначены отдельные статьи)."
          />
        </section>

        <ArticleBodyEditor
          v-model="form.body"
          :article-id="form.id"
          :saved-body="savedBody"
          :disabled="saving"
          :error="apiFieldError({ fieldErrors: formFieldErrors }, 'body')"
          @update:model-value="emit('field-change', 'body')"
          @materials-changed="emit('materials-changed')"
          @attach-scans="emit('attach-scans', $event)"
        />

        <section class="mentor-article-form-section">
          <div class="mentor-article-form-section__heading">
            <span class="mentor-muted">Связанные ассессменты</span>
            <strong>{{ form.assessmentIds.length }} выбрано</strong>
          </div>

          <UiEmptyState
            v-if="!availableAssessments.length"
            description="Для навыка пока нет доступных ассессментов."
            compact
          />

          <div
            v-else
            class="mentor-selection-grid"
          >
            <UiCheckbox
              v-for="assessment in availableAssessments"
              :key="assessment.id"
              v-model="form.assessmentIds"
              mode="multiple"
              :value="assessment.id"
              :label="assessment.title || 'Ассессмент без названия'"
              :description="assessment.description || ''"
              :disabled="saving"
            />
          </div>
        </section>

        <ArticleMaterialsManager
          :article-id="form.id"
          :materials="materials"
          :pending-files="pendingFiles"
          :file-input-key="fileInputKey"
          :loading-materials="loadingMaterials"
          :deleting-material-id="deletingMaterialId"
          :saving="saving"
          @files-change="emit('files-change', $event)"
          @remove-pending-file="emit('remove-pending-file', $event)"
          @download-material="emit('download-material', $event)"
          @request-delete-material="emit('request-delete-material', $event)"
        />
      </div>

      <template #footer>
        <div class="mentor-article-drawer__footer">
          <UiButton
            variant="secondary"
            label="Закрыть"
            :disabled="saving"
            @click="emit('close')"
          />

          <UiButton
            variant="primary"
            :loading="saving"
            loading-text="Сохранение..."
            :label="form.id ? 'Сохранить статью' : 'Создать статью'"
            @click="emit('save')"
          />
        </div>
      </template>
  </UiDrawer>
</template>

<style scoped>
.mentor-article-drawer {
  min-width: 0;
  padding-bottom: 4px;
}

.mentor-article-form-section {
  min-width: 0;
  padding: 14px;
  display: grid;
  gap: 14px;
  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 12px;
}

.mentor-article-form-section__heading {
  min-width: 0;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.mentor-article-form-section__heading strong {
  min-width: 0;
  color: var(--st-text);
  overflow-wrap: anywhere;
}

.mentor-article-drawer__footer {
  width: 100%;
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

@media (max-width: 640px) {
  .mentor-article-form-section {
    padding: 12px;
  }

  .mentor-article-drawer__footer,
  .mentor-article-drawer__footer > * {
    width: 100%;
  }

  .mentor-article-drawer__footer {
    flex-direction: column-reverse;
  }
}
</style>
