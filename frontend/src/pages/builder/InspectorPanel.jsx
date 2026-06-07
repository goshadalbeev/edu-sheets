import React from 'react';
import {
  CONTROL_TYPE_TO_GRADING_METHOD,
  FINAL_CONTROL_TYPES,
  GRADED_GRADING_METHODS,
  GRADING_METHOD_HINT,
  NON_GRADED_CONTROL_TYPES,
  enumLabels,
  isGradedControlType,
  label,
  metaDictionary,
  options,
} from '../../shared/constants';
import {
  Alert, Button, Checkbox, EmptyState, SelectInput, Tag, TextArea, TextInput,
} from '../../shared/ui';
import { Icon } from '../../shared/icons';
import { EnumOptions } from '../_shared';
import { EnumOptionsEditor } from './EnumOptionsEditor';
import {
  ADMISSION_RULE_TO_AGGREGATION,
  DEFAULT_PRESENT_VALUES,
  INDICATOR_MATRIX,
  buildDefaultIndicatorConfig,
  isValidIndicatorSource,
  isRuleOrphan,
  validateIndicatorConfig,
} from './utils';
import { FormulaEditor, extractIdRefs } from './FormulaEditor';

export function InspectorPanel({
  sheet,
  selection,
  onSelect,
  onUpdateSheet,
  onUpdateColumn,
  onPreviewUpdateColumn = null,
  onUpdateGroup,
  onUpdateRule,
  onDeleteColumn,
  onDeleteGroup,
  onDeleteRule,
  readOnly = false,
  structuralReadOnly = readOnly,
  rulesReadOnly = structuralReadOnly,
  allSheets = null,
  onUpsertValidation = null,
}) {
  if (!selection || selection.type === 'none') {
    return (
      <div className="inspector-body" style={{ minHeight: '100%' }}>
        <EmptyState
          icon="settings"
          title="Выберите элемент"
          description="Нажмите на столбец, группировку или правило — здесь появятся их свойства."
        />
      </div>
    );
  }

  if (selection.type === 'sheet' || !sheet) {
    return <SheetInspector sheet={sheet} onUpdate={onUpdateSheet} readOnly={readOnly} structuralReadOnly={structuralReadOnly} />;
  }

  if (selection.type === 'column') {
    const column = sheet.columns.find((c) => c.id === selection.id);
    if (!column) return <ColumnNotFound />;
    return (
      <ColumnInspector
        sheet={sheet}
        column={column}
        onUpdate={(patch) => onUpdateColumn(column.id, patch)}
        onPreviewUpdate={onPreviewUpdateColumn ? (patch) => onPreviewUpdateColumn(column.id, patch) : null}
        onDelete={structuralReadOnly || column.kind === 'SYSTEM' ? null : () => { onDeleteColumn(column.id); onSelect({ type: 'sheet' }); }}
        readOnly={readOnly}
        structuralReadOnly={structuralReadOnly}
        allSheets={allSheets}
        onUpsertValidation={onUpsertValidation ? (rule) => onUpsertValidation(column.id, rule) : null}
        onSelect={onSelect}
        onUpdateAnyColumn={readOnly ? () => {} : onUpdateColumn}
      />
    );
  }

  if (selection.type === 'group') {
    const group = sheet.groups.find((g) => g.id === selection.id);
    if (!group) return <ColumnNotFound label="Группировка" />;
    return (
      <GroupInspector
        sheet={sheet}
        group={group}
        onUpdate={(patch) => onUpdateGroup(group.id, patch)}
        onDelete={structuralReadOnly ? null : () => { onDeleteGroup(group.id); onSelect({ type: 'sheet' }); }}
        readOnly={structuralReadOnly}
      />
    );
  }

  if (selection.type === 'rule') {
    const ruleKind = selection.ruleKind;
    const rule = (sheet[ruleKind] || []).find((r) => r.id === selection.id);
    if (!rule) return <ColumnNotFound label="Правило" />;
    return (
      <RuleInspector
        sheet={sheet}
        rule={rule}
        ruleKind={ruleKind}
        onUpdate={(patch) => onUpdateRule(ruleKind, rule.id, patch)}
        onUpdateColumn={onUpdateColumn}
        onUpdateSheet={onUpdateSheet}
        onSelect={onSelect}
        onDelete={rulesReadOnly ? null : () => { onDeleteRule(ruleKind, rule.id); onSelect({ type: 'sheet' }); }}
        readOnly={readOnly}
        structuralReadOnly={structuralReadOnly}
      />
    );
  }

  return null;
}

function ColumnNotFound({ label: kind = 'Элемент' }) {
  return (
    <div className="inspector-body">
      <EmptyState icon="info" title={`${kind} не найден`} description="Возможно, был удалён из структуры." />
    </div>
  );
}

function SectionTitle({ icon, children, color }) {
  return (
    <div style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 11, fontWeight: 800, letterSpacing: '.08em', textTransform: 'uppercase', color: color || 'var(--brand-600)', marginBottom: 4 }}>
      {icon && <Icon name={icon} size={12} />}
      {children}
    </div>
  );
}

function SheetInspector({ sheet, onUpdate, readOnly = false, structuralReadOnly = readOnly }) {
  if (!sheet) {
    return <div className="inspector-body"><EmptyState icon="sheet" title="Нет листа" description="Добавьте лист в структуре." /></div>;
  }
  return (
    <div className="inspector-body">
      <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
        <div style={{
          width: 36, height: 36, borderRadius: 10,
          display: 'grid', placeItems: 'center',
          background: 'var(--brand-50)', color: 'var(--brand-600)',
        }}>
          <Icon name="sheet" size={18} />
        </div>
        <div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 11, fontWeight: 700, color: 'var(--text-muted)' }}>
            Лист
          </div>
          <div style={{ fontWeight: 700, fontSize: 15 }}>{sheet.title}</div>
        </div>
      </div>

      <SectionTitle icon="info">Свойства</SectionTitle>
      <TextInput label="Название" value={sheet.title} disabled={readOnly} onChange={(event) => !readOnly && onUpdate({ title: event.target.value })} />
    </div>
  );
}

function ColumnInspector({ sheet, column, onUpdate, onPreviewUpdate = null, onDelete, readOnly = false, structuralReadOnly = readOnly, allSheets = null, onUpsertValidation = null, onSelect = null, onUpdateAnyColumn = null }) {
  const visual = metaDictionary.columnKinds[column.kind];
  const validation = (sheet.validations || []).find((v) => v.columnId === column.id);
  const formatting = (sheet.formatting || []).find((f) => f.columnId === column.id);
  const conditionalRules = (sheet.conditional || []).filter((r) => r.columnId === column.id);

  const [tab, setTab] = React.useState('props');
  const supportsAttemptLog =
    (column.kind === 'CONTROL' && isGradedControlType(column.config?.controlType))
    || column.kind === 'LESSON'
    || column.kind === 'EXTRA_FIELD';
  const tabList = [
    { value: 'props', label: 'Свойства', icon: 'settings' },
    { value: 'config', label: 'Конфиг', icon: 'logic' },
    { value: 'rules', label: 'Оформление', icon: 'paint', count: (formatting ? 1 : 0) + conditionalRules.length },
    ...(supportsAttemptLog ? [{ value: 'attemptLog', label: 'Итерации', icon: 'history' }] : []),
  ];

  function updateConfig(patch) {
    onUpdate({ config: { ...(column.config || {}), ...patch } });
  }

  function previewUpdateConfig(patch) {
    if (!onPreviewUpdate) return;
    onPreviewUpdate({ config: { ...(column.config || {}), ...patch } });
  }

  function syncAttemptLabel(newTemplate) {
    if (!onUpdateAnyColumn) return;
    (sheet.columns || [])
      .filter((c) => c.id !== column.id && c.config?.attemptLog?.enabled)
      .forEach((col) => {
        onUpdateAnyColumn(col.id, {
          config: {
            ...col.config,
            attemptLog: { ...col.config.attemptLog, slotLabelTemplate: newTemplate },
          },
        });
      });
  }

  return (
    <>
      <div className="inspector-tabs">
        {tabList.map((t) => (
          <button key={t.value} type="button" className={`inspector-tab ${tab === t.value ? 'active' : ''}`} onClick={() => setTab(t.value)}>
            {t.label}
            {t.count !== undefined && t.count > 0 && <span style={{ marginLeft: 4, color: 'var(--text-muted)', fontFamily: 'var(--font-mono)' }}>{t.count}</span>}
          </button>
        ))}
      </div>

      <div className="inspector-body">
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <div style={{
            width: 36, height: 36, borderRadius: 10,
            display: 'grid', placeItems: 'center',
            background: visual?.color ? `${visual.color}1a` : 'var(--brand-50)',
            color: visual?.color || 'var(--brand-600)',
          }}>
            <Icon name={visual?.icon || 'columns'} size={18} />
          </div>
          <div style={{ minWidth: 0, flex: 1 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 11, fontWeight: 700, color: 'var(--text-muted)' }}>
              {label(column.kind, 'columnKind')}
            </div>
            <div className="truncate" style={{ fontWeight: 700, fontSize: 15 }}>{column.title}</div>
          </div>
          {onDelete && (
            <Button tone="danger-ghost" size="sm" icon="trash" onClick={onDelete}>Удалить</Button>
          )}
        </div>

        {tab === 'props' && (
          <>
            <SectionTitle icon="info">Основные</SectionTitle>
            <TextInput label="Название столбца" value={column.title} disabled={readOnly} onChange={(event) => !readOnly && onUpdate({ title: event.target.value })} />
            <TextInput
              label="Ширина (px)"
              type="number"
              min={60}
              max={400}
              value={column.width || 110}
              disabled={readOnly}
              onChange={(event) => !readOnly && onUpdate({ width: Number(event.target.value) })}
            />
            {column.kind !== 'INDICATOR' && column.kind !== 'SYSTEM' && (
              <Checkbox
                label="Редактируемые ячейки"
                checked={column.editable !== false}
                disabled={structuralReadOnly}
                onChange={(value) => !structuralReadOnly && onUpdate({ editable: value })}
                hint="Преподаватель сможет вводить данные в ячейки этого столбца"
              />
            )}
          </>
        )}

        {tab === 'config' && (
          <ColumnConfigEditor
            column={column}
            onUpdate={readOnly ? () => {} : updateConfig}
            onPreviewUpdate={readOnly ? null : previewUpdateConfig}
            onUpdateColumn={readOnly ? () => {} : onUpdate}
            sheet={sheet}
            readOnly={readOnly}
            validation={validation}
            allSheets={allSheets}
            onUpsertValidation={readOnly ? null : onUpsertValidation}
          />
        )}

        {tab === 'rules' && (
          <>
            <SectionTitle icon="paint" color="var(--cell-500)">Оформление ячеек</SectionTitle>
            {(formatting || conditionalRules.length > 0) ? (
              <>
                {formatting && (
                  <RuleSummary
                    icon="palette"
                    tone="info"
                    title="Стиль"
                    body={`${label(formatting.scope, 'formatScope')} · выравн. ${label(formatting.horizontalAlign, 'horizontalAlign')}`}
                    onClick={onSelect ? () => onSelect({ type: 'rule', id: formatting.id, ruleKind: 'formatting' }) : undefined}
                  />
                )}
                {conditionalRules.map((rule) => (
                  <RuleSummary
                    key={rule.id}
                    icon="bolt"
                    tone="warning"
                    title="Подсветка"
                    body={`${label(rule.conditionType, 'conditionType')} ${rule.conditionValue}`}
                    onClick={onSelect ? () => onSelect({ type: 'rule', id: rule.id, ruleKind: 'conditional' }) : undefined}
                  />
                ))}
              </>
            ) : (
              <div className="small" style={{ padding: 12, textAlign: 'center' }}>
                Нет оформления. Добавьте через «+ Оформление» в структуре.
              </div>
            )}
          </>
        )}

        {tab === 'attemptLog' && supportsAttemptLog && (
          <AttemptLogEditor
            column={column}
            config={column.config || {}}
            sheet={sheet}
            onUpdate={updateConfig}
            onSyncLabel={syncAttemptLabel}
          />
        )}
      </div>
    </>
  );
}

function RuleSummary({ icon, tone, title, body, onClick }) {
  return (
    <div
      onClick={onClick}
      style={{
        display: 'grid', gridTemplateColumns: '28px 1fr', gap: 10,
        padding: 10, border: '1px solid var(--border)', borderRadius: 8,
        background: 'var(--surface)',
        cursor: onClick ? 'pointer' : undefined,
      }}
    >
      <span className={`tag tone-${tone}`} style={{ alignSelf: 'start', justifyContent: 'center' }}><Icon name={icon} size={12} /></span>
      <div style={{ minWidth: 0 }}>
        <div style={{ fontWeight: 700, fontSize: 13 }}>{title}{onClick && <span style={{ marginLeft: 6, fontSize: 10, color: 'var(--text-muted)' }}>→</span>}</div>
        <div className="small" style={{ marginTop: 2 }}>{body}</div>
      </div>
    </div>
  );
}

const LESSON_STATUS_OPTIONS = [
  { value: 'PRESENT', label: 'Присутствовал',   color: '#E6F4EA', textColor: '#137333' },
  { value: 'ABSENT',  label: 'Отсутствовал',     color: '#FCE8E6', textColor: '#B31412' },
  { value: 'EXCUSED', label: 'По уваж. причине', color: '#FEF7E0', textColor: '#B06000' },
  { value: 'LATE',    label: 'Опоздал',           color: '#E8F0FE', textColor: '#1967D2' },
];
const LESSON_STANDARD_VALUES = new Set(['PRESENT', 'ABSENT', 'EXCUSED', 'LATE']);
const LESSON_ATTENDANCE_MODES = [
  { key: 'checkbox', label: 'Чекбокс (✓ / пусто)',  hint: 'По умолчанию — булева отметка' },
  { key: 'statuses', label: 'Несколько статусов',     hint: 'Присутствовал / Отсутствовал / По уваж. / Опоздал' },
  { key: 'custom',   label: 'Своё',                  hint: 'Свои варианты DROPDOWN' },
];
function lessonAttendanceMode(validation) {
  if (!validation || validation.inputType === 'CHECKBOX') return 'checkbox';
  if (validation.inputType === 'DROPDOWN') {
    const opts = validation.options || [];
    return opts.length === 4 && opts.every((o) => LESSON_STANDARD_VALUES.has(o.value)) ? 'statuses' : 'custom';
  }
  return 'checkbox';
}

function AttemptLogEditor({ column, config, sheet, onUpdate, onSyncLabel }) {
  const al = config.attemptLog || {};
  const enabled = al.enabled === true;

  function setAl(fields) {
    onUpdate({ attemptLog: { ...al, ...fields } });
  }

  const currentTemplate = al.slotLabelTemplate || 'Итерация {n}';
  const prefix = currentTemplate.replace(/\s*\{n\}.*$/, '').trim() || 'Итерация';

  function handleLabelChange(newPrefix) {
    const trimmed = (newPrefix || '').trim() || 'Итерация';
    const newTemplate = `${trimmed} {n}`;
    setAl({ slotLabelTemplate: newTemplate });
    if (onSyncLabel) onSyncLabel(newTemplate);
  }

  return (
    <>
      <SectionTitle icon="history">Итерации</SectionTitle>
      <p className="small" style={{ color: 'var(--text-muted)', margin: '0 0 8px' }}>
        Включите, чтобы под каждым студентом было N свёрнутых строк-слотов.
        В сводной ячейке отображается <strong>последняя заполненная</strong> итерация.
      </p>
      <Checkbox
        label="Вести итерации"
        checked={enabled}
        onChange={(value) => {
          if (value) {
            onUpdate({
              maxAttempts: null,
              attemptLog: {
                ...al,
                enabled: true,
                maxAttempts: al.maxAttempts ?? 10,
                aggregation: al.aggregation ?? 'LAST_FILLED',
                slotLabelTemplate: al.slotLabelTemplate ?? 'Итерация {n}',
              },
            });
          } else {
            onUpdate({ attemptLog: { ...al, enabled: false } });
          }
        }}
      />
      {enabled && (
        <div style={{ paddingLeft: 16, marginTop: 8, display: 'flex', flexDirection: 'column', gap: 8 }}>
          <TextInput
            label="Кол-во строк"
            type="number"
            min={1}
            max={20}
            value={al.maxAttempts ?? 10}
            onChange={(e) => setAl({ maxAttempts: Math.max(1, Math.min(20, Number(e.target.value))) })}
          />
          <TextInput
            label="Называть итерации"
            placeholder="Итерация"
            value={prefix}
            hint={`Превью: «${prefix} 1», «${prefix} 2», «${prefix} 3», …`}
            onChange={(e) => handleLabelChange(e.target.value)}
          />
        </div>
      )}
    </>
  );
}

function ReadOnlyWrapper({ disabled, children }) {
  if (disabled) {
    return <fieldset disabled style={{ border: 'none', padding: 0, margin: 0 }}>{children}</fieldset>;
  }
  return <>{children}</>;
}

function ColumnConfigEditor({ column, onUpdate, onPreviewUpdate = null, onUpdateColumn, sheet, readOnly = false, validation = null, allSheets = null, onUpsertValidation = null }) {
  const config = column.config || {};
  const [finalConflictName, setFinalConflictName] = React.useState(null);
  const [forceCustomMode, setForceCustomMode] = React.useState(false);
  React.useEffect(() => {
    if (validation?.inputType === 'CHECKBOX') setForceCustomMode(false);
  }, [validation?.inputType]);

  if (column.kind === 'CONTROL') {
    const ctrlType   = config.controlType || 'LAB';
    const isFinal    = FINAL_CONTROL_TYPES.includes(ctrlType);
    const isNonGraded = NON_GRADED_CONTROL_TYPES.includes(ctrlType);
    const isGraded   = !isFinal && !isNonGraded;

    function handleControlTypeChange(newControlType) {
      if (FINAL_CONTROL_TYPES.includes(newControlType)) {
        const conflicting = (sheet.columns || []).find(
          (c) => c.id !== column.id
            && c.kind === 'CONTROL'
            && FINAL_CONTROL_TYPES.includes(c.config?.controlType || 'LAB'),
        );
        if (conflicting) {
          setFinalConflictName(conflicting.title);
          return;
        }
        setFinalConflictName(null);
        const newGrading = CONTROL_TYPE_TO_GRADING_METHOD[newControlType];
        onUpdateColumn({
          gradingMethod: newGrading,
          config: {
            ...(column.config || {}),
            controlType: newControlType,
            maxScore: null,
            minScore: null,
            weight: null,
            maxAttempts: null,
            deadline: null,
            attemptLog: null,
          },
        });
        return;
      }

      if (NON_GRADED_CONTROL_TYPES.includes(newControlType)) {
        setFinalConflictName(null);
        onUpdateColumn({
          gradingMethod: null,
          config: {
            ...(column.config || {}),
            controlType: newControlType,
            maxScore: null,
            minScore: null,
            weight: null,
            maxAttempts: null,
            attemptLog: null,
          },
        });
        return;
      }

      setFinalConflictName(null);
      const cur = column.config || {};
      const fromFinalOrNonGraded =
        FINAL_CONTROL_TYPES.includes(cur.controlType)
        || NON_GRADED_CONTROL_TYPES.includes(cur.controlType);
      onUpdateColumn({
        gradingMethod: column.gradingMethod && GRADED_GRADING_METHODS.includes(column.gradingMethod)
          ? column.gradingMethod
          : 'POINTS',
        config: {
          ...cur,
          controlType: newControlType,
          maxScore:     fromFinalOrNonGraded ? 20 : (cur.maxScore ?? 20),
          minScore:     fromFinalOrNonGraded ? 10 : (cur.minScore ?? 10),
          weight:       fromFinalOrNonGraded ? 0  : (cur.weight ?? 0),
          maxAttempts:  fromFinalOrNonGraded ? 2  : (cur.maxAttempts ?? 2),
          required:     cur.required ?? true,
        },
      });
    }

    return (
      <ReadOnlyWrapper disabled={readOnly}>
        <SectionTitle icon="controlKind" color="var(--kind-control)">Параметры контроля</SectionTitle>
        {isFinal && (
          <Alert tone="info" title="Итоговая колонка">
            <p>
              Тип контроля «{label(ctrlType, 'controlType')}» — итоговая аттестация.
              Формат оценки: <strong>{GRADING_METHOD_HINT[CONTROL_TYPE_TO_GRADING_METHOD[ctrlType]] || '—'}</strong>.
            </p>
            <p className="small">вес / итерации для итоговой колонки не задаются.</p>
          </Alert>
        )}
        {isNonGraded && (
          <Alert tone="info" title="Без оценки">
            <p>
              Тип «{label(ctrlType, 'controlType')}» не оценивается. Колонка используется
              как маркер темы или посещаемости, но не как источник суммы/среднего балла.
            </p>
          </Alert>
        )}
        {finalConflictName && (
          <Alert tone="danger" title="Уже есть итоговая колонка">
            <p>В шаблоне уже есть итоговая колонка «{finalConflictName}». Допустима только одна.</p>
          </Alert>
        )}
        <SelectInput
          label="Тип контроля"
          value={ctrlType}
          onChange={(event) => handleControlTypeChange(event.target.value)}
        >
          <EnumOptions values={options.controlTypes} group="controlType" />
        </SelectInput>
        {isGraded && (
          <>
            <SelectInput
              label="Система оценивания"
              value={column.gradingMethod || 'POINTS'}
              onChange={(event) => onUpdateColumn({ gradingMethod: event.target.value })}
            >
              {GRADED_GRADING_METHODS.map((g) => (
                <option key={g} value={g}>{label(g, 'gradingMethod')}</option>
              ))}
            </SelectInput>
            {['POINTS', 'HUNDRED_POINT', 'PERCENTAGE'].includes(column.gradingMethod) && (
              <div className="form-grid cols-3">
                <TextInput label="Max балл" type="number" value={config.maxScore ?? 20} onChange={(event) => onUpdate({ maxScore: Number(event.target.value) })} />
                <TextInput label="Min балл" type="number" value={config.minScore ?? 10} onChange={(event) => onUpdate({ minScore: Number(event.target.value) })} />
                <TextInput label="Вес %" type="number" value={config.weight ?? 0} onChange={(event) => onUpdate({ weight: Number(event.target.value) })} />
              </div>
            )}
            <TextInput label="Срок сдачи" type="date" value={config.deadline || ''} onChange={(event) => onUpdate({ deadline: event.target.value })} />
            <div className="form-grid cols-2">
              <Checkbox label="Обязательный" checked={config.required !== false} onChange={(value) => onUpdate({ required: value })} />
            </div>
          </>
        )}
      </ReadOnlyWrapper>
    );
  }

  if (column.kind === 'LESSON') {
    const curMode = forceCustomMode ? 'custom' : lessonAttendanceMode(validation);
    function applyAttendanceMode(modeKey) {
      if (!onUpsertValidation) return;
      if (modeKey === 'checkbox') {
        setForceCustomMode(false);
        onUpsertValidation({ inputType: 'CHECKBOX', editable: true, required: false, options: null });
      } else if (modeKey === 'statuses') {
        setForceCustomMode(false);
        onUpsertValidation({ inputType: 'DROPDOWN', editable: true, required: false, options: LESSON_STATUS_OPTIONS });
        onUpdateColumn({ gradingMethod: null });
      } else if (modeKey === 'custom') {
        setForceCustomMode(true);
        const seed = validation?.options?.length ? validation.options : [];
        onUpsertValidation({ inputType: 'DROPDOWN', editable: true, required: false, options: seed });
        onUpdateColumn({ gradingMethod: null });
      }
    }
    return (
      <ReadOnlyWrapper disabled={readOnly}>
        <SectionTitle icon="lessonKind" color="var(--kind-lesson)">Параметры занятия</SectionTitle>
        <div className="form-grid cols-2">
          <TextInput label="Дата" type="date" value={config.date || ''} onChange={(event) => onUpdate({ date: event.target.value })} />
          <SelectInput label="Тип" value={config.lessonType || 'LECTURE'} onChange={(event) => onUpdate({ lessonType: event.target.value })}>
            <EnumOptions values={options.lessonTypes} group="lessonType" />
          </SelectInput>
        </div>
        <TextInput label="Тема" value={config.topic || ''} onChange={(event) => onUpdate({ topic: event.target.value })} />
        <SelectInput label="Формат" value={config.format || 'IN_PERSON'} onChange={(event) => onUpdate({ format: event.target.value })}>
          <EnumOptions values={options.lessonFormats} group="lessonFormat" />
        </SelectInput>
        <SectionTitle icon="lessonKind" color="var(--kind-lesson)">Как отмечаем посещаемость</SectionTitle>
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
          {LESSON_ATTENDANCE_MODES.map((m) => (
            <button
              key={m.key}
              type="button"
              className={`chip${curMode === m.key ? ' active' : ''}`}
              onClick={() => applyAttendanceMode(m.key)}
              title={m.hint}
              style={{ padding: '5px 10px', fontSize: 12 }}
            >
              {m.label}
            </button>
          ))}
        </div>
        {!onUpsertValidation && (
          <div className="small" style={{ color: 'var(--text-muted)', marginTop: 4 }}>
            Только чтение — изменение режима недоступно
          </div>
        )}
        <div className="small" style={{ color: 'var(--text-muted)', marginTop: 4 }}>
          Если этот LESSON используется в показателе «% посещаемости», проверьте,
          что в показателе выбран правильный вариант «присутствовал».
        </div>
        {curMode === 'custom' && (
          <EnumOptionsEditor
            value={validation?.options || []}
            onChange={(opts) => onUpsertValidation && onUpsertValidation({ inputType: 'DROPDOWN', editable: true, required: false, options: opts })}
            readOnly={!onUpsertValidation}
          />
        )}
      </ReadOnlyWrapper>
    );
  }

  if (column.kind === 'INDICATOR') {
    return (
      <ReadOnlyWrapper disabled={readOnly}>
        <IndicatorConfigEditor column={column} config={config} onUpdate={onUpdate} onPreviewUpdate={onPreviewUpdate} sheet={sheet} allSheets={allSheets} />
      </ReadOnlyWrapper>
    );
  }

  if (column.kind === 'EXTRA_FIELD') {
    return (
      <ReadOnlyWrapper disabled={readOnly}>
        <SectionTitle icon="extraKind" color="var(--kind-extra)">Доп. поле</SectionTitle>
        <SelectInput label="Тип данных" value={config.dataType || 'STRING'} onChange={(event) => onUpdate({ dataType: event.target.value })}>
          <EnumOptions values={options.dataTypes} group="dataType" />
        </SelectInput>
        <TextInput label="Значение по умолчанию" value={config.defaultValue || ''} onChange={(event) => onUpdate({ defaultValue: event.target.value })} />
      </ReadOnlyWrapper>
    );
  }

  return (
    <div className="small" style={{ padding: 12, textAlign: 'center' }}>
      Системные столбцы не имеют дополнительной конфигурации.
    </div>
  );
}

function IndicatorConfigEditor({ column, config, onUpdate, onPreviewUpdate = null, sheet, allSheets = null }) {
  const indicatorType = config.indicatorType || 'TOTAL_SCORE';
  const preset = INDICATOR_MATRIX[indicatorType] || INDICATOR_MATRIX.TOTAL_SCORE;
  const presetMeta = metaDictionary.indicatorPresets?.[indicatorType] || {};
  const [resetNotice, setResetNotice] = React.useState(null);
  const [showOtherSheets, setShowOtherSheets] = React.useState(false);
  const [sourceSearch, setSourceSearch] = React.useState('');
  const [otherSheetSearch, setOtherSheetSearch] = React.useState('');
  React.useEffect(() => {
    if ((config.sourceColumnIds || []).some((id) => !((sheet.columns || []).some((c) => String(c.id) === String(id))))) {
      setShowOtherSheets(true);
    }
  }, []);

  React.useEffect(() => {
    if (indicatorType !== 'ATTENDANCE_RATE') return;
    const srcIds = Array.isArray(config.sourceColumnIds) ? config.sourceColumnIds.map(Number) : [];
    if (srcIds.length === 0) return;
    const currentPresent = Array.isArray(config.presentValues) ? config.presentValues : [];
    const isDefaultOrEmpty = currentPresent.length === 0
      || (currentPresent.length === 1 && currentPresent[0] === 'PRESENT');
    if (!isDefaultOrEmpty) return;
    const allCols = allSheets ? allSheets.flatMap((s) => s.columns || []) : (sheet.columns || []);
    const allVals = allSheets ? allSheets.flatMap((s) => s.validations || []) : (sheet.validations || []);
    const allColsById = new Map(allCols.map((c) => [Number(c.id), c]));
    const firstLesson = srcIds.map((id) => allColsById.get(id)).find((c) => c?.kind === 'LESSON');
    if (!firstLesson) return;
    const srcVal = allVals.find((v) => Number(v.columnId) === Number(firstLesson.id));
    if (srcVal?.inputType === 'CHECKBOX' && !currentPresent.includes('true')) {
      onUpdate({ presentValues: ['true'] });
    } else if (srcVal?.inputType === 'DROPDOWN' && srcVal.options?.length) {
      const firstOpt = srcVal.options[0].value;
      if (!currentPresent.includes(firstOpt)) onUpdate({ presentValues: [firstOpt] });
    }
  }, [(config.sourceColumnIds || []).join(','), indicatorType]);

  const validationErrors = React.useMemo(() => validateIndicatorConfig(config, sheet, allSheets), [config, sheet, allSheets]);
  const errorsByField = React.useMemo(() => {
    const map = {};
    validationErrors.forEach((err) => {
      if (!map[err.field]) map[err.field] = [];
      map[err.field].push(err.message);
    });
    return map;
  }, [validationErrors]);
  const fieldError = (field) => (errorsByField[field] ? errorsByField[field].join('; ') : undefined);

  function changeIndicatorType(nextType) {
    const nextPreset = INDICATOR_MATRIX[nextType];
    if (!nextPreset) {
      onUpdate({ indicatorType: nextType });
      return;
    }
    const patch = {
      indicatorType: nextType,
      aggregationType: nextPreset.defaultAggregation,
    };
    patch.admissionRule = nextType === 'ADMISSION' ? 'ALL_REQUIRED_PASSED' : null;
    if (nextType === 'ATTENDANCE_RATE') {
      if (Array.isArray(config.presentValues) && config.presentValues.length > 0) {
        patch.presentValues = config.presentValues;
      } else {
        const allCols = allSheets ? allSheets.flatMap((s) => s.columns || []) : (sheet.columns || []);
        const allColsById = new Map(allCols.map((c) => [Number(c.id), c]));
        const allVals = allSheets ? allSheets.flatMap((s) => s.validations || []) : (sheet.validations || []);
        const srcIds = Array.isArray(config.sourceColumnIds) ? config.sourceColumnIds.map(Number) : [];
        const firstLesson = srcIds.map((id) => allColsById.get(id)).find((c) => c?.kind === 'LESSON');
        const srcVal = firstLesson ? allVals.find((v) => Number(v.columnId) === Number(firstLesson.id)) : null;
        if (srcVal?.inputType === 'CHECKBOX') {
          patch.presentValues = ['true'];
        } else if (srcVal?.inputType === 'DROPDOWN' && srcVal.options?.length) {
          patch.presentValues = [srcVal.options[0].value];
        } else {
          patch.presentValues = [...DEFAULT_PRESENT_VALUES];
        }
      }
    } else {
      patch.presentValues = null;
    }
    if (nextType === 'SEMESTER_GRADE') {
      const defaults = buildDefaultIndicatorConfig('SEMESTER_GRADE');
      patch.scaleMapping = Array.isArray(config.scaleMapping) && config.scaleMapping.length > 0
        ? config.scaleMapping
        : defaults.scaleMapping;
      patch.sourceIndicatorId = config.sourceIndicatorId ?? null;
    } else {
      patch.scaleMapping = null;
      patch.sourceIndicatorId = null;
    }
    if (nextType === 'CUSTOM') {
      patch.expression = config.expression ?? '';
      patch.dependencyColumnIds = Array.isArray(config.dependencyColumnIds) ? config.dependencyColumnIds : [];
    } else {
      patch.expression = null;
      patch.dependencyColumnIds = null;
    }
    patch.threshold = nextType === 'ADMISSION' && patch.admissionRule !== 'ALL_REQUIRED_PASSED' ? (config.threshold ?? null) : null;
    onUpdate(patch);
    setResetNotice(`Агрегация сброшена на «${label(nextPreset.defaultAggregation, 'aggregationType')}», т.к. для «${label(nextType, 'indicatorType')}» она другая.`);
  }

  function changeAggregation(nextAgg) {
    const patch = { aggregationType: nextAgg };
    if (indicatorType === 'ADMISSION') {
      const ruleEntry = Object.entries(ADMISSION_RULE_TO_AGGREGATION).find(([, agg]) => agg === nextAgg);
      patch.admissionRule = ruleEntry ? ruleEntry[0] : null;
      if (patch.admissionRule === 'ALL_REQUIRED_PASSED') patch.threshold = null;
    }
    onUpdate(patch);
  }

  const columnsById = React.useMemo(() => new Map((sheet.columns || []).map((c) => [Number(c.id), c])), [sheet.columns]);
  const allColumnsById = React.useMemo(() => {
    const pool = allSheets ? allSheets.flatMap((s) => s.columns || []) : (sheet.columns || []);
    return new Map(pool.map((c) => [Number(c.id), c]));
  }, [allSheets, sheet.columns]);
  const currentSourceIds = Array.isArray(config.sourceColumnIds) ? config.sourceColumnIds.map(Number) : [];
  const availableSources = (sheet.columns || []).filter(
    (c) => c.id !== column.id
      && isValidIndicatorSource(c, indicatorType, config),
  );
  const crossSheetSources = currentSourceIds.filter((id) => {
    if (columnsById.has(id)) return false;
    const col = allColumnsById.get(id);
    return col != null && isValidIndicatorSource(col, indicatorType, config);
  });
  const otherSheetSources = React.useMemo(() => {
    if (!allSheets) return [];
    return allSheets
      .filter((s) => s.id !== sheet?.id)
      .flatMap((s) => (s.columns || [])
        .filter((c) => isValidIndicatorSource(c, indicatorType, config))
        .map((c) => ({ ...c, _sheetTitle: s.title })));
  }, [allSheets, sheet, indicatorType, config]);
  const incompatibleSources = currentSourceIds.filter((id) => {
    const col = allColumnsById.get(id);
    return col != null && !isValidIndicatorSource(col, indicatorType, config);
  });
  const selectedSourceSet = new Set(currentSourceIds.map(String));
  const totalAvailableSourceCount = availableSources.length + otherSheetSources.length;

  function toggleSource(id) {
    const numId = Number(id);
    const next = new Set(currentSourceIds.map(String));
    if (next.has(String(numId))) next.delete(String(numId));
    else next.add(String(numId));
    onUpdate({ sourceColumnIds: Array.from(next).map(Number) });
  }
  function clearIncompatible() {
    onUpdate({ sourceColumnIds: currentSourceIds.filter((id) => !incompatibleSources.includes(id)) });
  }

  const showAggregationStep = indicatorType !== 'ADMISSION';
  const numericIndicators = new Set(['TOTAL_SCORE', 'AVERAGE_SCORE', 'ATTENDANCE_RATE']);
  const showRoundingStep = numericIndicators.has(indicatorType);

  return (
    <>
      <SectionTitle icon="indicatorKind" color="var(--kind-indicator)">Итоговый показатель</SectionTitle>
      <div className="small" style={{ color: 'var(--text-muted)', marginTop: -4 }}>
        Формат: <strong>{label(column.gradingMethod || preset.defaultGradingMethod, 'gradingMethod')}</strong>
      </div>

      {resetNotice && (
        <Alert tone="info" title="Параметры сброшены">
          <div style={{ marginTop: 4 }}>
            {resetNotice}{' '}
            <Button size="xs" tone="ghost" onClick={() => setResetNotice(null)}>Понятно</Button>
          </div>
        </Alert>
      )}

      <div>
        <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>1. Показатель</div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: 6 }}>
          {options.indicatorTypes.map((tp) => {
            const meta = metaDictionary.indicatorPresets?.[tp] || {};
            const active = indicatorType === tp;
            const fullLabel = meta.label || label(tp, 'indicatorType');
            return (
              <button
                key={tp}
                type="button"
                className={`chip-card kind-indicator ${active ? 'active' : ''}`}
                onClick={() => !active && changeIndicatorType(tp)}
                style={{ textAlign: 'left', padding: 8 }}
                title={`${fullLabel}${meta.shortDescription ? ' — ' + meta.shortDescription : ''}`}
              >
                <div className="chip-card-icon"><Icon name={meta.icon || 'indicatorKind'} size={16} /></div>
                <div className="chip-card-text">
                  <strong style={{ fontSize: 12 }}>{fullLabel}</strong>
                  <span className="small" style={{ fontSize: 11 }}>{meta.shortDescription || ''}</span>
                </div>
              </button>
            );
          })}
        </div>
        {presetMeta.resultFormat && (
          <div className="small" style={{ marginTop: 4, color: 'var(--text-muted)' }}>
            Формат результата: <strong>{presetMeta.resultFormat}</strong>
          </div>
        )}
      </div>

      {showAggregationStep && (
        <div>
          <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>2. Как считаем</div>
          <SelectInput
            label="Агрегация"
            value={config.aggregationType || preset.defaultAggregation}
            onChange={(event) => changeAggregation(event.target.value)}
            error={fieldError('aggregationType')}
          >
            {preset.allowedAggregations.map((agg) => (
              <option key={agg} value={agg}>{label(agg, 'aggregationType')}</option>
            ))}
          </SelectInput>
        </div>
      )}

      {indicatorType !== 'CUSTOM' && (
      <div>
        <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>
          3. Источники{' '}
          <span style={{ color: 'var(--text-muted)', fontWeight: 400 }}>
            (выбрано {selectedSourceSet.size} из {totalAvailableSourceCount}
            {preset.allowedSourceKinds.length > 0 ? ' · ' + preset.allowedSourceKinds.map((k) => label(k, 'columnKind')).join(', ') : ''}
            {preset.requiresNumericSources ? ' — числовые' : ''})
          </span>
        </div>
        {availableSources.length === 0 && otherSheetSources.length === 0 && crossSheetSources.length === 0
          ? <div className="small">Нет доступных столбцов-источников подходящего типа</div>
          : availableSources.length > 0 && (
            <>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4, marginBottom: 6 }}>
                <input
                  type="text"
                  placeholder="Поиск источника…"
                  value={sourceSearch}
                  onChange={(e) => setSourceSearch(e.target.value)}
                  style={{ fontSize: 12, padding: '4px 8px', border: '1px solid var(--border)', borderRadius: 4, background: 'var(--surface)', color: 'var(--text)', width: '100%', boxSizing: 'border-box' }}
                />
                <div style={{ display: 'flex', gap: 6 }}>
                  <button
                    type="button"
                    className="chip"
                    style={{ padding: '3px 8px', fontSize: 11 }}
                    onClick={() => {
                      const next = new Set(currentSourceIds.map(String));
                      availableSources.forEach((c) => next.add(String(c.id)));
                      onUpdate({ sourceColumnIds: Array.from(next).map(Number) });
                    }}
                  >
                    Выбрать все
                  </button>
                  <button
                    type="button"
                    className="chip"
                    style={{ padding: '3px 8px', fontSize: 11 }}
                    onClick={() => {
                      const removeSet = new Set(availableSources.map((c) => String(c.id)));
                      onUpdate({ sourceColumnIds: currentSourceIds.filter((id) => !removeSet.has(String(id))) });
                    }}
                  >
                    Снять все
                  </button>
                </div>
              </div>
              {(() => {
                const filtered = availableSources.filter(
                  (c) => !sourceSearch || c.title.toLowerCase().includes(sourceSearch.toLowerCase()),
                );
                return (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: 2, maxHeight: 200, overflowY: 'auto', border: '1px solid var(--border)', borderRadius: 4, padding: '4px 8px' }}>
                    {filtered.length === 0 && <div className="small" style={{ padding: '4px 0' }}>Ничего не найдено</div>}
                    {filtered.map((c) => {
                      const isActive = selectedSourceSet.has(String(c.id));
                      return (
                        <label key={c.id} style={{ display: 'flex', alignItems: 'center', gap: 6, cursor: 'pointer', fontSize: 12, padding: '3px 0' }}>
                          <input
                            type="checkbox"
                            checked={isActive}
                            onChange={() => toggleSource(c.id)}
                            style={{ cursor: 'pointer' }}
                          />
                          <span>{c.title}</span>
                        </label>
                      );
                    })}
                  </div>
                );
              })()}
            </>
          )
        }

        {otherSheetSources.length > 0 && (
          <div style={{ marginTop: 6 }}>
            <button
              type="button"
              className="chip"
              onClick={() => setShowOtherSheets((v) => !v)}
              style={{ padding: '4px 10px', fontSize: 11, maxWidth: '100%', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}
            >
              {showOtherSheets
                ? '− Скрыть другие листы'
                : `+ Другие листы${crossSheetSources.length > 0 ? ` (выбрано ${crossSheetSources.length})` : ''}`}
            </button>
            {showOtherSheets && (
              <div style={{ marginTop: 6 }}>
                <div style={{ display: 'flex', flexDirection: 'column', gap: 4, marginBottom: 6 }}>
                  <input
                    type="text"
                    placeholder="Поиск источника…"
                    value={otherSheetSearch}
                    onChange={(e) => setOtherSheetSearch(e.target.value)}
                    style={{ fontSize: 12, padding: '4px 8px', border: '1px solid var(--border)', borderRadius: 4, background: 'var(--surface)', color: 'var(--text)', width: '100%', boxSizing: 'border-box' }}
                  />
                  <div style={{ display: 'flex', gap: 6 }}>
                    <button
                      type="button"
                      className="chip"
                      style={{ padding: '3px 8px', fontSize: 11 }}
                      onClick={() => {
                        const next = new Set(currentSourceIds.map(String));
                        otherSheetSources.forEach((c) => next.add(String(c.id)));
                        onUpdate({ sourceColumnIds: Array.from(next).map(Number) });
                      }}
                    >
                      Выбрать все
                    </button>
                    <button
                      type="button"
                      className="chip"
                      style={{ padding: '3px 8px', fontSize: 11 }}
                      onClick={() => {
                        const removeSet = new Set(otherSheetSources.map((c) => String(c.id)));
                        onUpdate({ sourceColumnIds: currentSourceIds.filter((id) => !removeSet.has(String(id))) });
                      }}
                    >
                      Снять все
                    </button>
                  </div>
                </div>
                {(() => {
                  const filtered = otherSheetSources.filter(
                    (c) => !otherSheetSearch || c.title.toLowerCase().includes(otherSheetSearch.toLowerCase()) || (c._sheetTitle || '').toLowerCase().includes(otherSheetSearch.toLowerCase()),
                  );
                  return (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 2, maxHeight: 200, overflowY: 'auto', border: '1px solid var(--border)', borderRadius: 4, padding: '4px 8px' }}>
                      {filtered.length === 0 && <div className="small" style={{ padding: '4px 0' }}>Ничего не найдено</div>}
                      {filtered.map((c) => {
                        const isActive = selectedSourceSet.has(String(c.id));
                        return (
                          <label key={c.id} style={{ display: 'flex', alignItems: 'center', gap: 6, cursor: 'pointer', fontSize: 12, padding: '3px 0' }}>
                            <input
                              type="checkbox"
                              checked={isActive}
                              onChange={() => toggleSource(c.id)}
                              style={{ cursor: 'pointer' }}
                            />
                            <span>
                              {c.title}
                              {c._sheetTitle && <span style={{ opacity: 0.55, marginLeft: 4, fontSize: 10 }}>· {c._sheetTitle}</span>}
                            </span>
                          </label>
                        );
                      })}
                    </div>
                  );
                })()}
              </div>
            )}
          </div>
        )}
        {incompatibleSources.length > 0 && (
          <Alert tone="danger" title={`Выбрано ${incompatibleSources.length} несовместимых источников`}>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, margin: '6px 0' }}>
              {incompatibleSources.map((id) => {
                const col = allColumnsById.get(id);
                return (
                  <Tag key={id} tone="danger">
                    {col?.title || `#${id}`} · {col ? label(col.kind, 'columnKind') : '—'}
                  </Tag>
                );
              })}
            </div>
            <Button size="sm" tone="danger-ghost" icon="trash" onClick={clearIncompatible}>
              Очистить несовместимые
            </Button>
          </Alert>
        )}
        {fieldError('sourceColumnIds') && !incompatibleSources.length && (
          <div className="small" style={{ color: 'var(--danger-500)', marginTop: 4 }}>{fieldError('sourceColumnIds')}</div>
        )}
      </div>
      )}

      <IndicatorScenarioParams
        columnId={column.id}
        indicatorType={indicatorType}
        aggregationType={config.aggregationType || preset.defaultAggregation}
        config={config}
        sheet={sheet}
        allSheets={allSheets}
        onUpdate={onUpdate}
        onPreviewUpdate={onPreviewUpdate}
        fieldError={fieldError}
      />

      <div>
        <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>5. Оформление ячеек</div>
        <SelectInput
          label="Режим окраски"
          value={config.colorMode || 'AUTO'}
          onChange={(event) => onUpdate({ colorMode: event.target.value })}
        >
          <option value="AUTO">Авто — по сценарию</option>
          <option value="CUSTOM">Своя шкала</option>
          <option value="NONE">Без окраски</option>
        </SelectInput>
        {(config.colorMode || 'AUTO') === 'CUSTOM' && (
          <ColorThresholdEditor
            thresholds={Array.isArray(config.colorThresholds) ? config.colorThresholds : []}
            onChange={(next) => onUpdate({ colorThresholds: next })}
          />
        )}
      </div>

      {showRoundingStep && (
        <div>
          <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>6. Округление</div>
          <SelectInput label="Округление" value={config.rounding || 'NONE'} onChange={(event) => onUpdate({ rounding: event.target.value })}>
            <EnumOptions values={options.roundingModes} group="roundingMode" />
          </SelectInput>
        </div>
      )}
    </>
  );
}

function IndicatorScenarioParams({ columnId, indicatorType, aggregationType, config, sheet, allSheets = null, onUpdate, onPreviewUpdate = null, fieldError }) {
  const formulaColumns = React.useMemo(() => {
    const sheets = allSheets?.length ? allSheets : [sheet];
    return sheets.flatMap((s) => (s.columns || [])
      .filter((c) => c.kind !== 'SYSTEM')
      .filter((c) => String(c.id) !== String(columnId))
      .map((c) => (String(s.id) === String(sheet?.id)
        ? c
        : { ...c, title: `${c.title} · ${s.title}`, _sheetTitle: s.title })));
  }, [allSheets, sheet, columnId]);

  function updateExpressionWithDependencies(val, live = false) {
    const usedIds = extractIdRefs(val);
    const depIds = formulaColumns
      .filter((c) => usedIds.has(String(c.id)))
      .map((c) => Number(c.id));
    const patch = { expression: val, dependencyColumnIds: depIds };
    if (live && onPreviewUpdate) onPreviewUpdate(patch);
    else onUpdate(patch);
  }

  if (
    (indicatorType === 'TOTAL_SCORE' && (aggregationType === 'SUM' || aggregationType === 'WEIGHTED_AVERAGE'))
    || (indicatorType === 'AVERAGE_SCORE' && (aggregationType === 'AVERAGE' || aggregationType === 'WEIGHTED_AVERAGE'))
  ) {
    return null;
  }

  if (indicatorType === 'ADMISSION') {
    const rule = config.admissionRule || 'ALL_REQUIRED_PASSED';
    return (
      <div>
        <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>4. Правило допуска</div>
        <SelectInput
          label="Правило"
          value={rule}
          onChange={(event) => {
            const nextRule = event.target.value;
            onUpdate({
              admissionRule: nextRule,
              aggregationType: ADMISSION_RULE_TO_AGGREGATION[nextRule],
              threshold: nextRule === 'ALL_REQUIRED_PASSED' ? null : (config.threshold ?? 0),
            });
          }}
          error={fieldError('admissionRule')}
        >
          <EnumOptions values={options.admissionRules} group="admissionRule" />
        </SelectInput>
        {rule !== 'ALL_REQUIRED_PASSED' && (
          <TextInput
            label={rule === 'MIN_ATTENDANCE' ? 'Порог, %' : 'Порог'}
            type="number"
            value={config.threshold ?? ''}
            onChange={(event) => onUpdate({ threshold: event.target.value === '' ? null : Number(event.target.value) })}
            error={fieldError('threshold')}
            hint={
              rule === 'MIN_COUNT' ? 'Сколько источников должны быть сданы'
                : rule === 'MIN_TOTAL_SCORE' ? 'Минимальная сумма баллов'
                : 'Минимальный процент посещаемости'
            }
          />
        )}
      </div>
    );
  }

  if (indicatorType === 'SEMESTER_GRADE') {
    return (
      <div>
        <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>4. Шкала оценок</div>
        {aggregationType === 'SCALE_MAPPING' && (
          <ScaleMappingEditor
            mapping={Array.isArray(config.scaleMapping) ? config.scaleMapping : []}
            onChange={(next) => onUpdate({ scaleMapping: next })}
            error={fieldError('scaleMapping')}
          />
        )}
        {aggregationType === 'CUSTOM' && (
          <FormulaEditor
            label="Выражение"
            value={config.expression || ''}
            onLiveChange={(val) => updateExpressionWithDependencies(val, true)}
            onChange={(val) => updateExpressionWithDependencies(val, false)}
            columns={formulaColumns}
            error={fieldError('expression') || fieldError('dependencyColumnIds')}
          />
        )}
      </div>
    );
  }

  if (indicatorType === 'ATTENDANCE_RATE') {
    return (
      <>
        <PresentValuesEditor
          values={Array.isArray(config.presentValues) ? config.presentValues : []}
          onChange={(next) => onUpdate({ presentValues: next })}
          error={fieldError('presentValues')}
        />
        <div className="small" style={{ color: 'var(--text-muted)', marginTop: 4 }}>
          Ориентируйтесь на способ отметки LESSON-столбцов:
          для чекбокса выбирайте «Чекбокс (✓)», для «Несколько статусов» — «Присутствовал»,
          для «Своё» — вручную укажите значение, соответствующее присутствию.
        </div>
      </>
    );
  }

  if (indicatorType === 'CUSTOM') {
    return (
      <div>
        <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>4. Формула</div>
        <p className="small" style={{ color: 'var(--text-muted)', margin: '0 0 6px' }}>
          Введите <code style={{ fontFamily: 'var(--font-mono, monospace)', fontSize: 11 }}>@</code> и
          начните вводить название колонки — появится список для вставки.
          Например:{' '}
          <code style={{ fontFamily: 'var(--font-mono, monospace)', fontSize: 11 }}>
            ROUND((@Лаб1 + @Лаб2) / 2)
          </code>
        </p>
        <FormulaEditor
          value={config.expression || ''}
          onLiveChange={(val) => updateExpressionWithDependencies(val, true)}
          onChange={(val) => updateExpressionWithDependencies(val, false)}
          columns={formulaColumns}
          error={fieldError('expression') || fieldError('dependencyColumnIds')}
        />
      </div>
    );
  }

  return null;
}

const PRESENT_PRESETS = [
  { key: 'present',  label: 'Присутствовал', value: 'PRESENT', match: (v) => v === 'PRESENT', hint: 'Для DROPDOWN с 4 статусами (Присутствовал / Отсутствовал / …)' },
  { key: 'checkbox', label: 'Чекбокс (✓)',   value: 'true',    match: (v) => v === 'true' || v === '✓', hint: 'Для LESSON × CHECKBOX' },
  { key: 'plus',     label: '+',              value: '+',       match: (v) => v === '+', hint: null },
  { key: 'one',      label: '1',              value: '1',       match: (v) => v === '1', hint: null },
  { key: 'custom',   label: 'Своё',           value: null,      match: null,             hint: null },
];

function PresentValuesEditor({ values, onChange, error }) {
  const current = values?.[0] ?? null;
  const matchedPreset = PRESENT_PRESETS.find(
    (p) => p.key !== 'custom' && (p.match ? p.match(current) : p.value === current),
  );
  const [forceCustom, setForceCustom] = React.useState(false);
  const activeKey = forceCustom
    ? 'custom'
    : (matchedPreset?.key ?? (current ? 'custom' : null));
  const [customVal, setCustomVal] = React.useState(
    (!matchedPreset && current) ? (current ?? '') : ''
  );

  React.useEffect(() => {
    if (!values || values.length === 0) setForceCustom(false);
  }, [values]);

  function pickPreset(preset) {
    if (preset.key === 'custom') {
      setForceCustom(true);
      setCustomVal('');
      onChange([]);
    } else {
      setForceCustom(false);
      onChange([preset.value]);
    }
  }

  return (
    <div>
      <div className="small" style={{ fontWeight: 700, marginBottom: 6 }}>
        4. Что считать «присутствовал»
      </div>
      <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
        {PRESENT_PRESETS.map((p) => (
          <button
            key={p.key}
            type="button"
            className={`chip${activeKey === p.key ? ' active' : ''}`}
            onClick={() => pickPreset(p)}
            title={p.hint || ''}
            style={{ padding: '5px 10px', fontSize: 12 }}
          >
            {p.label}
          </button>
        ))}
      </div>
      {activeKey === 'custom' && (
        <div style={{ marginTop: 6 }}>
          <input
            type="text"
            className="input"
            value={customVal}
            onChange={(e) => {
              setCustomVal(e.target.value);
              onChange(e.target.value ? [e.target.value] : []);
            }}
            placeholder="например, ✓ или OK"
            style={{ width: '100%', fontSize: 12, padding: '4px 8px' }}
          />
          {!customVal && (
            <div className="small" style={{ color: 'var(--danger-500)', marginTop: 2 }}>
              Укажите значение
            </div>
          )}
        </div>
      )}
      {error && <div className="small" style={{ color: 'var(--danger-500)', marginTop: 4 }}>{error}</div>}
    </div>
  );
}

function ScaleMappingEditor({ mapping, onChange, error }) {
  function update(idx, patch) {
    onChange(mapping.map((row, i) => (i === idx ? { ...row, ...patch } : row)));
  }
  function addRow() {
    onChange([...mapping, { from: 0, to: 0, grade: 0 }]);
  }
  function removeRow(idx) {
    onChange(mapping.filter((_, i) => i !== idx));
  }
  return (
    <div style={{ marginTop: 8 }}>
      <div className="small" style={{ fontWeight: 700, marginBottom: 4 }}>Шкала диапазонов</div>
      <div style={{ display: 'grid', gap: 4 }}>
        {mapping.map((row, idx) => (
          <div key={idx} style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr) minmax(0,1fr) auto', gap: 4 }}>
            <TextInput label="От" type="number" value={row.from ?? ''} onChange={(e) => update(idx, { from: Number(e.target.value) })} />
            <TextInput label="До" type="number" value={row.to ?? ''} onChange={(e) => update(idx, { to: Number(e.target.value) })} />
            <TextInput label="Оценка" value={row.grade ?? ''} onChange={(e) => update(idx, { grade: e.target.value })} />
            <Button size="sm" tone="danger-ghost" icon="trash" onClick={() => removeRow(idx)}>—</Button>
          </div>
        ))}
      </div>
      <Button size="sm" tone="ghost" icon="plus" onClick={addRow} style={{ marginTop: 6 }}>
        Добавить диапазон
      </Button>
      {error && <div className="small" style={{ color: 'var(--danger-500)', marginTop: 4 }}>{error}</div>}
    </div>
  );
}

function ColorThresholdEditor({ thresholds, onChange }) {
  function update(idx, patch) {
    onChange(thresholds.map((row, i) => (i === idx ? { ...row, ...patch } : row)));
  }
  function addRow() {
    const last = thresholds[thresholds.length - 1];
    const nextFrom = last != null ? Number(last.to) + 1 : 0;
    onChange([...thresholds, {
      from: nextFrom,
      to: nextFrom + 20,
      background: '#e6f7e6',
      text: '#1e6e1e',
      label: '',
    }]);
  }
  function removeRow(idx) {
    onChange(thresholds.filter((_, i) => i !== idx));
  }
  return (
    <div style={{ marginTop: 8 }}>
      <div className="small" style={{ fontWeight: 700, marginBottom: 4 }}>Пороги цвета</div>
      {thresholds.length === 0 && (
        <div className="small" style={{ color: 'var(--text-muted)', marginBottom: 6 }}>
          Нет диапазонов — ячейки окрашиваться не будут.
        </div>
      )}
      <div style={{ display: 'grid', gap: 6 }}>
        {thresholds.map((row, idx) => (
          <div
            key={idx}
            style={{
              border: '1px solid var(--border)', borderRadius: 8,
              padding: 8, background: 'var(--surface)',
            }}
          >
            <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr) auto', gap: 4, marginBottom: 6 }}>
              <TextInput
                label="От"
                type="number"
                value={row.from ?? ''}
                onChange={(e) => update(idx, { from: Number(e.target.value) })}
              />
              <TextInput
                label="До"
                type="number"
                value={row.to ?? ''}
                onChange={(e) => update(idx, { to: Number(e.target.value) })}
              />
              <Button
                size="sm"
                tone="danger-ghost"
                icon="trash"
                onClick={() => removeRow(idx)}
                style={{ alignSelf: 'flex-end' }}
              >
                —
              </Button>
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr) auto', gap: 4, alignItems: 'flex-end' }}>
              <TextInput
                label="Фон"
                type="color"
                value={row.background || '#ffffff'}
                onChange={(e) => update(idx, { background: e.target.value })}
              />
              <TextInput
                label="Текст"
                type="color"
                value={row.text || '#222222'}
                onChange={(e) => update(idx, { text: e.target.value })}
              />
              <div
                style={{
                  width: 36, height: 36, borderRadius: 8,
                  border: '1px solid var(--border)',
                  backgroundColor: row.background || '#ffffff',
                  display: 'flex', alignItems: 'center', justifyContent: 'center',
                  marginBottom: 2,
                }}
              >
                <span style={{ color: row.text || '#222222', fontSize: 11, fontWeight: 700 }}>Аб</span>
              </div>
            </div>
          </div>
        ))}
      </div>
      <Button size="sm" tone="ghost" icon="plus" onClick={addRow} style={{ marginTop: 6 }}>
        Добавить диапазон
      </Button>
    </div>
  );
}

function GroupInspector({ sheet, group, onUpdate, onDelete, readOnly = false }) {
  const selectedColumns = new Set((group.columnIds || []).map(String));
  function toggleColumn(id) {
    if (readOnly) return;
    const next = new Set(selectedColumns);
    const strId = String(id);
    if (next.has(strId)) next.delete(strId);
    else next.add(strId);
    onUpdate({ columnIds: Array.from(next).map(Number) });
  }
  return (
    <div className="inspector-body">
      <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
        <div style={{
          width: 36, height: 36, borderRadius: 10,
          display: 'grid', placeItems: 'center',
          background: 'var(--brand-50)', color: 'var(--brand-600)',
        }}>
          <Icon name="grid" size={18} />
        </div>
        <div style={{ flex: 1 }}>
          <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--text-muted)' }}>
            Группировка
          </div>
          <div style={{ fontWeight: 700, fontSize: 15 }}>{group.title}</div>
        </div>
        {!structuralReadOnly && onDelete && (
          <Button tone="danger-ghost" size="sm" icon="trash" onClick={onDelete}>Удалить</Button>
        )}
      </div>

      <SectionTitle icon="info">Свойства</SectionTitle>
      <TextInput label="Название" value={group.title} disabled={readOnly} onChange={(event) => !readOnly && onUpdate({ title: event.target.value })} />
      <Checkbox
        label="Свёрнута по умолчанию"
        checked={!!group.collapsedByDefault}
        disabled={readOnly}
        onChange={(value) => !readOnly && onUpdate({ collapsedByDefault: value })}
      />

      <SectionTitle icon="columns" color="var(--brand-600)">Столбцы группы</SectionTitle>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
        {sheet.columns.filter((c) => c.kind !== 'SYSTEM').map((c) => {
          const isActive = selectedColumns.has(String(c.id));
          return (
            <button
              key={c.id}
              type="button"
              className={`chip ${isActive ? 'active' : ''}`}
              onClick={() => toggleColumn(c.id)}
              disabled={readOnly}
              style={{ padding: '5px 10px', fontSize: 12, cursor: readOnly ? 'default' : undefined }}
            >
              {c.title}
            </button>
          );
        })}
      </div>
    </div>
  );
}

function RuleInspector({ sheet, rule, ruleKind, onUpdate, onUpdateColumn, onUpdateSheet, onSelect, onDelete, readOnly = false, structuralReadOnly = readOnly }) {
  const meta = metaDictionary.cellRuleTypes[ruleKind];
  const nonSystemCols = sheet.columns.filter((c) => c.kind !== 'SYSTEM' && c.kind !== 'INDICATOR');
  const isOrphan = isRuleOrphan(rule, ruleKind, sheet);
  const columnSelectRef = React.useRef(null);

  const assignedCol = rule.columnId != null
    ? sheet.columns.find((c) => String(c.id) === String(rule.columnId))
    : null;
  const isIndicatorTarget = ruleKind === 'conditional' && assignedCol?.kind === 'INDICATOR';

  return (
    <div className="inspector-body">
      <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
        <div style={{
          width: 36, height: 36, borderRadius: 10,
          display: 'grid', placeItems: 'center',
          background: 'var(--cell-50)', color: 'var(--cell-500)',
        }}>
          <Icon name={meta?.icon || 'paint'} size={18} />
        </div>
        <div style={{ flex: 1 }}>
          <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--text-muted)' }}>
            {ruleKind === 'formatting' ? 'Стиль' : 'Подсветка'}
          </div>
          <div style={{ fontWeight: 700, fontSize: 15 }}>
            {sheet.columns.find((c) => String(c.id) === String(rule.columnId))?.title || `Правило #${rule.id}`}
          </div>
        </div>
        {!structuralReadOnly && onDelete && (
          <Button tone="danger-ghost" size="sm" icon="trash" onClick={onDelete}>Удалить</Button>
        )}
      </div>

      {isOrphan && (
        <Alert tone="danger" title="Правило ссылается на удалённый столбец. Переназначьте или удалите.">
          <div style={{ marginTop: 8, display: 'flex', gap: 8 }}>
            {!structuralReadOnly && <Button size="sm" tone="primary" onClick={() => columnSelectRef.current?.focus()}>Выбрать столбец</Button>}
            {!structuralReadOnly && onDelete && <Button size="sm" tone="danger" onClick={onDelete}>Удалить правило</Button>}
          </div>
        </Alert>
      )}

      {isIndicatorTarget && (
        <Alert tone="warning" title="Итоговый показатель — подсветка не рекомендуется">
          <div className="small" style={{ marginTop: 4 }}>
            У итоговых показателей есть собственное оформление в настройках показателя. Эта подсветка может конфликтовать с ним.
          </div>
        </Alert>
      )}

      {ruleKind === 'formatting' && (
        <fieldset disabled={readOnly} style={{ border: 'none', padding: 0, margin: 0 }}>
          <SectionTitle icon="palette" color="var(--info-500)">Стиль ячеек</SectionTitle>
          <SelectInput ref={columnSelectRef} label="Столбец" value={rule.columnId ?? ''} disabled={structuralReadOnly} onChange={(event) => !structuralReadOnly && onUpdate({ columnId: event.target.value === '' ? null : Number(event.target.value) })}>
            <option value="">— не назначено —</option>
            {sheet.columns.filter((c) => c.kind !== 'SYSTEM').map((c) => <option key={c.id} value={c.id}>{c.title}</option>)}
          </SelectInput>
          <div className="form-grid cols-2">
            <SelectInput label="Область" value={rule.scope || 'ALL'} onChange={(event) => onUpdate({ scope: event.target.value })}>
              <EnumOptions values={options.formatScopes} group="formatScope" />
            </SelectInput>
            <SelectInput label="Выравн. по гориз." value={rule.horizontalAlign || 'LEFT'} onChange={(event) => onUpdate({ horizontalAlign: event.target.value })}>
              <EnumOptions values={options.horizontalAligns} group="horizontalAlign" />
            </SelectInput>
          </div>
          <div className="form-grid cols-3">
            <Checkbox label="Жирный" checked={!!rule.bold} onChange={(value) => onUpdate({ bold: value })} />
            <Checkbox label="Курсив" checked={!!rule.italic} onChange={(value) => onUpdate({ italic: value })} />
            <Checkbox label="Перенос" checked={!!rule.wrapText} onChange={(value) => onUpdate({ wrapText: value })} />
          </div>
          <div className="form-grid cols-2">
            <TextInput label="Цвет текста" type="color" value={rule.textColor || '#222738'} onChange={(event) => onUpdate({ textColor: event.target.value })} />
            <TextInput label="Цвет фона" type="color" value={rule.backgroundColor || '#ffffff'} onChange={(event) => onUpdate({ backgroundColor: event.target.value })} />
          </div>
        </fieldset>
      )}

      {ruleKind === 'conditional' && (
        <fieldset disabled={readOnly} style={{ border: 'none', padding: 0, margin: 0 }}>
          <SectionTitle icon="bolt" color="var(--warning-500)">Подсветка по условию</SectionTitle>
          <SelectInput ref={columnSelectRef} label="Столбец" value={rule.columnId ?? ''} disabled={structuralReadOnly} onChange={(event) => !structuralReadOnly && onUpdate({ columnId: event.target.value === '' ? null : Number(event.target.value), applyTo: 'CELL' })}>
            <option value="">— не назначено —</option>
            {nonSystemCols.map((c) => <option key={c.id} value={c.id}>{c.title}</option>)}
          </SelectInput>
          <SelectInput label="Условие" value={rule.conditionType || 'LESS_THAN'} onChange={(event) => onUpdate({ conditionType: event.target.value })}>
            <EnumOptions values={options.conditionTypes} group="conditionType" />
          </SelectInput>
          <TextInput label="Значение" value={rule.conditionValue || ''} onChange={(event) => onUpdate({ conditionValue: event.target.value })} />
          <div className="form-grid cols-2">
            <TextInput label="Цвет текста" type="color" value={rule.textColor || '#c22929'} onChange={(event) => onUpdate({ textColor: event.target.value })} />
            <TextInput label="Цвет фона" type="color" value={rule.backgroundColor || '#fdeaea'} onChange={(event) => onUpdate({ backgroundColor: event.target.value })} />
          </div>
          <div className="form-grid cols-3">
            <Checkbox label="Жирный" checked={!!rule.bold} onChange={(value) => onUpdate({ bold: value })} />
            <Checkbox label="Курсив" checked={!!rule.italic} onChange={(value) => onUpdate({ italic: value })} />
            <Checkbox label="Зачёркнут" checked={!!rule.strikethrough} onChange={(value) => onUpdate({ strikethrough: value })} />
          </div>
        </fieldset>
      )}
    </div>
  );
}
