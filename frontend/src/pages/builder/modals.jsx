import React from 'react';
import { label, metaDictionary, options } from '../../shared/constants';
import { useForm } from '../../shared/store';
import {
  Button, Modal, SelectInput, TextInput, TextArea,
} from '../../shared/ui';
import { Icon } from '../../shared/icons';
import { EnumOptions, FormModal } from '../_shared';
import { defaultColumnConfig, defaultCellRule } from './utils';

export function NewSheetModal({ onClose, onSave }) {
  const form = useForm({ title: 'Новый лист' });
  return (
    <FormModal
      title="Новый лист"
      description="Введите название листа."
      onClose={onClose}
      onSubmit={(event) => { event.preventDefault(); onSave(form.values); }}
      submitIcon="plus"
      submitText="Создать лист"
    >
      <TextInput label="Название" required {...form.bind('title')} />
    </FormModal>
  );
}

const COLUMN_KINDS = [
  { kind: 'CONTROL', title: 'Вид контроля', description: 'Лабораторные, контрольные, экзамены — ячейки редактируются преподавателем.' },
  { kind: 'LESSON', title: 'Занятие', description: 'Конкретные лекции, семинары и лабораторные — обычно для посещаемости.' },
  { kind: 'INDICATOR', title: 'Итоговый показатель', description: 'Агрегирует данные других столбцов: сумма, среднее, допуск.' },
  { kind: 'EXTRA_FIELD', title: 'Доп. поле', description: 'Дополнительная колонка с произвольным типом данных.' },
];

export function NewColumnModal({ onClose, onSave, sheet }) {
  const [kind, setKind] = React.useState('CONTROL');
  const defaults = React.useMemo(() => defaultColumnConfig(kind), [kind]);
  const [title, setTitle] = React.useState(defaults.title);
  React.useEffect(() => { setTitle(defaults.title); }, [kind]);

  function submit(event) {
    event.preventDefault();
    onSave({ ...defaults, title });
  }

  return (
    <Modal
      title="Добавить столбец"
      description="Выберите тип, далее детали можно настроить в инспекторе."
      onClose={onClose}
      wide
      footer={
        <>
          <Button onClick={onClose}>Отмена</Button>
          <Button type="submit" tone="primary" icon="plus" onClick={submit}>Добавить</Button>
        </>
      }
    >
      <form onSubmit={submit} className="form-grid">
        <div>
          <div style={{ fontSize: 11, fontWeight: 800, letterSpacing: '.08em', textTransform: 'uppercase', color: 'var(--text-muted)', marginBottom: 8 }}>
            Тип столбца
          </div>
          <div className="chip-grid">
            {COLUMN_KINDS.map((item) => {
              const visual = metaDictionary.columnKinds[item.kind];
              const cssKind = item.kind.toLowerCase().replace('_field', '');
              return (
                <button
                  key={item.kind}
                  type="button"
                  className={`chip-card kind-${cssKind} ${kind === item.kind ? 'active' : ''}`}
                  onClick={() => setKind(item.kind)}
                >
                  <div className="chip-card-icon">
                    <Icon name={visual?.icon || 'columns'} size={18} />
                  </div>
                  <div className="chip-card-text">
                    <strong>{item.title}</strong>
                    <span>{item.description}</span>
                  </div>
                </button>
              );
            })}
          </div>
        </div>

        <TextInput label="Название столбца" required value={title} onChange={(event) => setTitle(event.target.value)} />

        <div style={{
          padding: 14,
          borderRadius: 10,
          background: 'var(--surface-subtle)',
          border: '1px solid var(--border)',
          display: 'grid', gap: 6, fontSize: 13,
        }}>
          <strong style={{ fontSize: 13 }}>Что появится:</strong>
          <div className="small">
            {kind === 'CONTROL' && 'Редактируемая колонка с max/min баллами, обязательностью и весом. После добавления выставьте тип контроля и срок.'}
            {kind === 'LESSON' && 'Колонка занятия с датой, темой и форматом. Часто используется на листе посещаемости.'}
            {kind === 'INDICATOR' && 'Итоговый столбец с формулой. Не редактируется преподавателем, считается автоматически по источникам.'}
            {kind === 'EXTRA_FIELD' && 'Произвольное поле любого типа данных (строка/число/дата и т. п.). Полезно для комментариев.'}
          </div>
        </div>
      </form>
    </Modal>
  );
}

const RULE_KINDS = [
  { kind: 'formatting', title: 'Стиль', description: 'Шрифт, цвет, выравнивание, перенос текста.' },
  { kind: 'conditional', title: 'Подсветка', description: 'Окраска ячейки по условию.' },
];

export function NewRuleModal({ onClose, onSave, sheet }) {
  const [ruleKind, setRuleKind] = React.useState('formatting');
  const [selectedColumnIds, setSelectedColumnIds] = React.useState(new Set());

  const columns = React.useMemo(() => {
    return sheet.columns.filter((c) => {
      if (c.kind === 'SYSTEM') return false;
      if (ruleKind === 'conditional' && c.kind === 'INDICATOR') return false;
      return true;
    });
  }, [sheet.columns, ruleKind]);

  React.useEffect(() => {
    if (ruleKind !== 'conditional') return;
    const allowedIds = new Set(columns.map((c) => c.id));
    setSelectedColumnIds((prev) => {
      const next = new Set();
      let changed = false;
      prev.forEach((id) => { if (allowedIds.has(id)) next.add(id); else changed = true; });
      return changed ? next : prev;
    });
  }, [ruleKind, columns]);

  function submit(event) {
    event.preventDefault();
    if (selectedColumnIds.size === 0) return;
    onSave(ruleKind, Array.from(selectedColumnIds), null);
  }

  return (
    <Modal
      title="Добавить оформление"
      description="Выберите тип оформления и столбцы."
      onClose={onClose}
      wide
      footer={
        <>
          <div style={{ flex: 1, fontSize: 13, color: 'var(--text-muted)' }}>
            {selectedColumnIds.size > 0 ? `Будет создано ${selectedColumnIds.size} правил(а)` : ''}
          </div>
          <Button onClick={onClose}>Отмена</Button>
          <Button type="submit" tone="primary" icon="plus" onClick={submit} disabled={selectedColumnIds.size === 0}>
            Добавить
          </Button>
        </>
      }
    >
      <form onSubmit={submit} className="form-grid">
        <div>
          <div style={{ fontSize: 11, fontWeight: 800, letterSpacing: '.08em', textTransform: 'uppercase', color: 'var(--text-muted)', marginBottom: 8 }}>
            Тип оформления
          </div>
          <div className="chip-grid">
            {RULE_KINDS.map((item) => {
              const meta = metaDictionary.cellRuleTypes[item.kind];
              return (
                <button
                  key={item.kind}
                  type="button"
                  className={`chip-card kind-${item.kind === 'formatting' ? 'lesson' : 'control'} ${ruleKind === item.kind ? 'active' : ''}`}
                  onClick={() => setRuleKind(item.kind)}
                >
                  <div className="chip-card-icon"><Icon name={meta?.icon || 'paint'} size={18} /></div>
                  <div className="chip-card-text">
                    <strong>{item.title}</strong>
                    <span>{item.description}</span>
                  </div>
                </button>
              );
            })}
          </div>
        </div>

        <div style={{ marginTop: 8 }}>
          <div style={{ fontSize: 11, fontWeight: 800, letterSpacing: '.08em', textTransform: 'uppercase', color: 'var(--text-muted)', marginBottom: 8 }}>
            Выберите столбцы
          </div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
            {columns.map((c) => {
              const isActive = selectedColumnIds.has(c.id);
              return (
                <button
                  key={c.id}
                  type="button"
                  className={`chip ${isActive ? 'active' : ''}`}
                  style={{ padding: '5px 10px', fontSize: 12 }}
                  onClick={() => {
                    const next = new Set(selectedColumnIds);
                    if (next.has(c.id)) next.delete(c.id);
                    else next.add(c.id);
                    setSelectedColumnIds(next);
                  }}
                >
                  {c.title}
                </button>
              );
            })}
          </div>
          {ruleKind === 'conditional' && (
            <div className="small" style={{ marginTop: 6, color: 'var(--text-muted)' }}>
              Итоговые показатели недоступны — у них своё оформление в настройках показателя.
            </div>
          )}
        </div>
      </form>
    </Modal>
  );
}

export function NewGroupModal({ onClose, onSave, sheet }) {
  const form = useForm({ title: 'Новый модуль', columnIds: [], collapsedByDefault: false });
  function submit(event) {
    event.preventDefault();
    if (!form.values.title.trim()) return;
    onSave(form.values);
  }
  return (
    <FormModal
      title="Новая группировка столбцов"
      description="Объединяет несколько столбцов под общим заголовком."
      onClose={onClose}
      onSubmit={submit}
      submitIcon="plus"
      submitText="Создать"
    >
      <TextInput label="Название" required {...form.bind('title')} />
      <div>
        <div style={{ fontSize: 12, fontWeight: 600, marginBottom: 6 }}>Выберите столбцы</div>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
          {sheet.columns.filter((c) => c.kind !== 'SYSTEM').map((c) => {
            const isActive = (form.values.columnIds || []).includes(c.id);
            return (
              <button
                key={c.id}
                type="button"
                className={`chip ${isActive ? 'active' : ''}`}
                onClick={() => {
                  const current = new Set(form.values.columnIds || []);
                  if (current.has(c.id)) current.delete(c.id); else current.add(c.id);
                  form.update('columnIds', Array.from(current));
                }}
                style={{ padding: '5px 10px', fontSize: 12 }}
              >
                {c.title}
              </button>
            );
          })}
          {sheet.columns.filter((c) => c.kind !== 'SYSTEM').length === 0 && (
            <div className="small">Сначала добавьте столбцы в лист.</div>
          )}
        </div>
      </div>
    </FormModal>
  );
}
