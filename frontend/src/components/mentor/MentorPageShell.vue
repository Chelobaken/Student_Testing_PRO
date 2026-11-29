<script setup>
import WorkspacePageShell from '@/components/layout/WorkspacePageShell.vue'

defineProps({
  title: {
    type: String,
    required: true,
  },
  subtitle: {
    type: String,
    default: '',
  },
})
</script>

<template>
  <WorkspacePageShell
    class="mentor-page"
    :title="title"
    :subtitle="subtitle"
  >
    <template
      v-if="$slots.actions"
      #actions
    >
      <slot name="actions" />
    </template>

    <slot />
  </WorkspacePageShell>
</template>

<style>
.mentor-page {
  min-width: 0;
}

.mentor-page__header {
  padding: 18px 20px;

  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;

  color: var(--st-text);
  background: var(--st-surface);

  border: 1px solid var(--st-border);
  border-radius: 14px;
}

.mentor-page__heading {
  min-width: 0;
}

.mentor-page__title,
.mentor-page__subtitle {
  margin: 0;
}

.mentor-page__title {
  font-size: clamp(24px, 3vw, 32px);
}

.mentor-page__subtitle {
  margin-top: 6px;

  max-width: 820px;

  color: var(--st-text-secondary);

  font-size: 13px;
  line-height: 1.55;
}

.mentor-page__header-actions,
.mentor-actions,
.mentor-inline-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.mentor-layout {
  min-width: 0;

  display: grid;
  grid-template-columns:
    minmax(0, 1fr)
    minmax(320px, 0.82fr);
  gap: 16px;
  align-items: start;
}

.mentor-stack {
  min-width: 0;

  display: grid;
  gap: 16px;
}

.mentor-grid {
  display: grid;
  grid-template-columns:
    repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.mentor-grid--3 {
  grid-template-columns:
    repeat(3, minmax(0, 1fr));
}

.mentor-grid--4 {
  grid-template-columns:
    repeat(4, minmax(0, 1fr));
}

.mentor-stat-grid {
  display: grid;
  grid-template-columns:
    repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.mentor-stat {
  min-width: 0;
  padding: 13px 14px;

  display: grid;
  gap: 4px;

  color: var(--st-text);
  background: var(--st-surface-muted);

  border: 1px solid var(--st-border);
  border-radius: 10px;
}

.mentor-stat__label {
  color: var(--st-text-secondary);

  font-size: 11px;
  font-weight: var(--st-font-weight-bold);
}

.mentor-stat__value {
  overflow-wrap: anywhere;

  font-size: 17px;
  font-weight: var(--st-font-weight-bold);
}

.mentor-muted {
  color: var(--st-text-secondary);

  font-size: 12px;
  line-height: 1.5;
}

.mentor-list {
  display: grid;
  gap: 9px;
}

.mentor-list-item {
  padding: 12px;

  display: grid;
  gap: 8px;

  color: var(--st-text);
  background: var(--st-surface-muted);

  border: 1px solid var(--st-border);
  border-radius: 9px;
}

.mentor-list-item__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.mentor-list-item__title {
  min-width: 0;

  font-weight: var(--st-font-weight-bold);
  overflow-wrap: anywhere;
}

.mentor-list-item__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;

  color: var(--st-text-secondary);

  font-size: 11px;
}

.mentor-status {
  width: fit-content;
  padding: 3px 7px;

  color: var(--st-text-secondary);
  background: var(--st-surface-muted);

  border: 1px solid var(--st-border);
  border-radius: 999px;

  font-size: 11px;
  font-weight: var(--st-font-weight-bold);
}

.mentor-status--success {
  color: var(--st-success);
  background: var(--st-success-soft);
  border-color: var(--st-success);
}

.mentor-status--warning {
  color: var(--st-warning);
  background: var(--st-warning-soft);
  border-color: var(--st-warning);
}

.mentor-status--danger {
  color: var(--st-danger);
  background: var(--st-danger-soft);
  border-color: var(--st-danger);
}

.mentor-selection-grid {
  display: grid;
  grid-template-columns:
    repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.mentor-scroll-list {
  max-height: 370px;
  overflow: auto;

  padding-right: 3px;

  display: grid;
  gap: 7px;
}

.mentor-divider {
  height: 1px;
  background: var(--st-border);
}

/* Команда радиокнопок без рамки fieldset (например, «Кому назначить ассессмент»). */
.mentor-assign-target {
  margin: 0;
  padding: 0;
  min-width: 0;
  display: grid;
  gap: 8px;
  border: 0;
}

.mentor-assessment-ai-feedback {
  margin-top: 14px;
}

.mentor-field-label {
  margin-bottom: 6px;

  display: block;

  color: var(--st-text);

  font-size: 13px;
  font-weight: var(--st-font-weight-bold);
}

.mentor-file-list {
  display: grid;
  gap: 7px;
}

.mentor-file-item {
  padding: 9px 10px;

  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;

  color: var(--st-text);
  background: var(--st-surface-muted);

  border: 1px solid var(--st-border);
  border-radius: 8px;
}

.mentor-row-card {
  padding: 14px;

  display: grid;
  gap: 12px;

  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 10px;
}

.mentor-row-card__header {
  display: grid;
  grid-template-columns:
    minmax(0, 1fr) auto;
  gap: 10px;
  align-items: end;
}



.mentor-entity-list {
  min-width: 0;

  display: grid;
  gap: 10px;
}


.mentor-entity-card {
  min-width: 0;
  padding: 13px 14px;

  display: grid;
  gap: 10px;

  color: var(--st-text);
  background: var(--st-surface-muted);

  border: 1px solid var(--st-border);
  border-radius: 11px;
}

.mentor-entity-card--selected {
  border-color: var(--st-primary);
  box-shadow: 0 0 0 1px var(--st-primary-soft);
}

.mentor-entity-card__header {
  min-width: 0;

  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.mentor-entity-card__heading {
  min-width: 0;

  display: grid;
  gap: 4px;
}

.mentor-entity-card__eyebrow {
  color: var(--st-text-secondary);

  font-size: 11px;
  font-weight: var(--st-font-weight-bold);
}

.mentor-entity-card__title {
  margin: 0;

  color: var(--st-text);

  font-size: 14px;
  font-weight: var(--st-font-weight-bold);
  line-height: 1.4;
  overflow-wrap: anywhere;
}

.mentor-entity-card__description {
  margin: 0;

  color: var(--st-text-secondary);

  font-size: 12px;
  line-height: 1.55;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.mentor-entity-card__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 10px;

  color: var(--st-text-secondary);

  font-size: 11px;
}

.mentor-entity-card__meta > span {
  overflow-wrap: anywhere;
}

.mentor-entity-card__actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
}


.mentor-choice-list {
  display: grid;
  gap: 7px;
}

.mentor-choice-row {
  min-width: 0;
  padding: 9px 10px;

  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 10px;
  align-items: center;

  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 9px;
}

.mentor-choice-row__copy {
  min-width: 0;

  display: grid;
  gap: 3px;
}

.mentor-choice-row__title {
  color: var(--st-text);

  font-size: 13px;
  font-weight: var(--st-font-weight-bold);
  overflow-wrap: anywhere;
}

.mentor-choice-row__meta {
  color: var(--st-text-secondary);

  font-size: 11px;
  overflow-wrap: anywhere;
}

.mentor-summary-strip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;

  color: var(--st-text-secondary);

  font-size: 12px;
}

.mentor-summary-strip strong {
  color: var(--st-text);
}



@media (max-width: 1180px) {
  .mentor-layout {
    grid-template-columns: 1fr;
  }

  .mentor-stat-grid {
    grid-template-columns:
      repeat(2, minmax(0, 1fr));
  }

  .mentor-grid--4 {
    grid-template-columns:
      repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .mentor-grid--3 {
    grid-template-columns:
      repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .mentor-page__header {
    padding: 16px;

    flex-direction: column;
  }

  .mentor-page__header-actions {
    width: 100%;
  }

  .mentor-page__header-actions > .ui-button {
    flex: 1 1 auto;
  }

  .mentor-grid,
  .mentor-grid--3,
  .mentor-grid--4,
  .mentor-selection-grid,
  .mentor-stat-grid {
    grid-template-columns: 1fr;
  }

  .mentor-actions--mobile-stack,
  .mentor-inline-actions--mobile-stack {
    align-items: stretch;
    flex-direction: column;
  }

  .mentor-actions--mobile-stack > .ui-button,
  .mentor-inline-actions--mobile-stack > .ui-button {
    width: 100%;
  }

  .mentor-row-card__header {
    grid-template-columns: 1fr;
  }

  .mentor-file-item,
  .mentor-list-item__header,
  .mentor-entity-card__header {
    align-items: stretch;
    flex-direction: column;
  }

  .mentor-choice-row {
    grid-template-columns: 1fr;
  }

  .mentor-entity-card__actions {
    align-items: stretch;
    flex-direction: column;
  }

  .mentor-entity-card__actions > .ui-button,
  .mentor-entity-card__actions > a {
    width: 100%;
  }
}
</style>
