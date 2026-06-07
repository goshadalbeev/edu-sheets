import React from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../../app/AuthProvider';
import { usePrototype, findById, nextId, mappers } from '../../shared/store';
import { fullName, label, metaDictionary } from '../../shared/constants';
import {
  Alert, Badge, Button, ButtonLink, EmptyState, IconButton, LoadingState, Modal,
} from '../../shared/ui';
import { Icon } from '../../shared/icons';
import { SheetCanvas } from './SheetCanvas';
import { StructurePanel } from './StructurePanel';
import { InspectorPanel } from './InspectorPanel';
import { NewColumnModal, NewGroupModal, NewRuleModal, NewSheetModal } from './modals';
import {
  addColumnToSheet,
  defaultCellRule,
  isRuleOrphan,
  moveColumn,
  newEmptySheet,
  validateIndicatorConfig,
} from './utils';

function dtoToLocalVersion(detailed) {
  if (!detailed) return null;
  const v = detailed.version;
  return {
    id: v.id,
    templateId: v.templateId,
    number: v.versionNumber,
    status: v.status,
    changeComment: v.changeComment,
    createdAt: v.createdAt,
    createdBy: v.createdBy,
    sheets: (detailed.sheets || []).map((s) => ({
      id: s.id,
      title: s.title,
      order: s.orderNum,
      columns: (s.columns || []).map((c) => ({
        id: c.id,
        columnKey: c.columnKey,
        title: c.title,
        kind: c.columnKind,
        editable: c.editable,
        width: c.width || 110,
        gradingMethod: c.gradingMethod,
        config: { ...(c.config || {}), ...(c.dataType != null ? { dataType: c.dataType } : {}) },
        order: c.orderNum,
      })),
      groups: (s.columnGroups || []).map((g) => ({
        id: g.id,
        title: g.title,
        primaryColumnId: g.primaryColumnId,
        columnIds: (g.columns || []).map((x) => x.columnId),
        collapsedByDefault: g.collapsedByDefault,
      })),
      formulas: (detailed.formulas || [])
        .filter((f) => (s.columns || []).some((c) => c.id === f.targetColumnId))
        .map((f) => ({
          id: f.id,
          title: f.title,
          targetColumnId: f.targetColumnId,
          expression: f.expression,
          dependencyColumnIds: f.dependencyColumnIds || [],
        })),
      validations: (s.columns || [])
        .filter((c) => c.validationRule)
        .map((c) => ({
          id: c.validationRule.id,
          columnId: c.id,
          inputType: c.validationRule.inputType,
          editable: c.validationRule.editable,
          required: c.validationRule.required,
          minValue: c.validationRule.minValue,
          maxValue: c.validationRule.maxValue,
          defaultValue: c.validationRule.defaultValue,
          options: c.validationRule.options,
          errorMessage: c.validationRule.errorMessage,
        })),
      formatting: (s.columns || []).flatMap((c) =>
        (c.formattingRules || []).map((r) => ({
          id: r.id,
          columnId: c.id,
          scope: r.scope,
          bold: r.bold,
          italic: r.italic,
          backgroundColor: r.backgroundColor,
          textColor: r.textColor,
          horizontalAlign: r.horizontalAlign,
          verticalAlign: r.verticalAlign,
          wrapText: r.wrapText,
        })),
      ),
      conditional: (s.columns || []).flatMap((c) =>
        (c.conditionalFormattingRules || []).map((r) => ({
          id: r.id,
          columnId: c.id,
          applyTo: r.applyTo,
          conditionType: r.conditionType,
          conditionValue: r.conditionValue,
          backgroundColor: r.backgroundColor,
          textColor: r.textColor,
          bold: r.bold,
          italic: r.italic,
          strikethrough: r.strikethrough,
          priority: r.priority,
        })),
      ),
    })),
  };
}

export function TemplateVersionBuilderPage() {
  const { versionId } = useParams();
  const { data, save, refetch } = usePrototype();
  const navigate = useNavigate();
  const { user, api } = useAuth();

  const [detailedLoaded, setDetailedLoaded] = React.useState(false);
  const [loadError, setLoadError] = React.useState(null);
  const [selectedSheetId, setSelectedSheetId] = React.useState(null);
  const [selection, setSelection] = React.useState({ type: 'sheet' });
  const [modal, setModal] = React.useState(null);
  const [orphanCount, setOrphanCount] = React.useState(0);
  const [zoom, setZoom] = React.useState(() => {
    const saved = localStorage.getItem('builder.zoom');
    return saved ? parseFloat(saved) : 1;
  });
  const handleZoomChange = React.useCallback((z) => {
    setZoom(z);
    localStorage.setItem('builder.zoom', String(z));
  }, []);
  const [publishIssues, setPublishIssues] = React.useState(null);
  React.useEffect(() => {
    let cancelled = false;
    setDetailedLoaded(false);
    api.core.templateVersions.get(versionId)
      .then((detailed) => {
        if (cancelled) return;
        const local = dtoToLocalVersion(detailed);
        if (!local) return;

        let localOrphans = 0;
        local.sheets.forEach(s => {
          ['formatting', 'conditional'].forEach(k => {
             localOrphans += (s[k] || []).filter(r => isRuleOrphan(r, k, s)).length;
          });
        });
        if (localOrphans > 0) {
          console.warn(`Найдено ${localOrphans} правил оформления без привязки к столбцам.`);
        }
        setOrphanCount(localOrphans);

        save((current) => {
          const existing = current.versions.find((v) => String(v.id) === String(local.id));
          const versions = existing
            ? current.versions.map((v) => (String(v.id) === String(local.id) ? local : v))
            : [...current.versions, local];
          return { ...current, versions };
        });
        setDetailedLoaded(true);
      })
      .catch((err) => {
        if (!cancelled) setLoadError(err);
      });
    return () => { cancelled = true; };
  }, [versionId, api, save]);

  const version = findById(data.versions, versionId);
  const template = findById(data.templates, version?.templateId);

  const isDraft = !!version && version.status === 'DRAFT';
  const isPublishedContentEditable = !!version && version.status === 'PUBLISHED' && !template?.isSystem;
  const structuralReadOnly = !isDraft;
  const contentReadOnly = !(isDraft || isPublishedContentEditable);

  const [creatingFrom, setCreatingFrom] = React.useState(false);
  async function createNewRevision() {
    if (!template || !version) return;
    setCreatingFrom(true);
    try {
      const newVersion = await api.core.templates.createFrom(
        template.id,
        version.id,
        { createdBy: fullName(user) || null, changeComment: 'Новая редакция' },
      );
      save((current) => ({
        ...current,
        versions: [...current.versions, mappers.version(newVersion)],
      }));
      navigate(`/template-versions/${newVersion.id}`);
    } catch (e) {
      alert(e.message || 'Ошибка создания редакции');
    } finally {
      setCreatingFrom(false);
    }
  }

  const sheet = React.useMemo(() => {
    if (!version) return null;
    if (selectedSheetId) return findById(version.sheets, selectedSheetId) || version.sheets[0] || null;
    return version.sheets[0] || null;
  }, [version, selectedSheetId]);

  React.useEffect(() => {
    if (sheet && !selectedSheetId) setSelectedSheetId(sheet.id);
  }, [sheet, selectedSheetId]);

  if (loadError) {
    return (
      <div className="page-container">
        <EmptyState
          icon="layers"
          title="Не удалось загрузить версию"
          description={loadError?.message || 'Сервис шаблонов недоступен. Попробуйте позже.'}
          action={<ButtonLink to="/templates" tone="primary" icon="arrowLeft">К шаблонам</ButtonLink>}
        />
      </div>
    );
  }

  if (!detailedLoaded) {
    return (
      <div className="page-container">
        <LoadingState title="Загрузка версии" description="Получаем структуру шаблона…" />
      </div>
    );
  }

  if (!version) {
    return (
      <div className="page-container">
        <EmptyState icon="layers" title="Версия не найдена" description="Откройте шаблон из списка." action={<ButtonLink to="/templates" tone="primary" icon="arrowLeft">К шаблонам</ButtonLink>} />
      </div>
    );
  }

  function updateVersion(mutator) {
    save((current) => ({
      ...current,
      versions: current.versions.map((v) => (v.id === version.id ? mutator(v) : v)),
      templates: current.templates.map((t) => (t.id === template?.id ? { ...t, updatedAt: new Date().toISOString() } : t)),
    }));
  }

  function updateSheet(mutator) {
    updateVersion((v) => ({
      ...v,
      sheets: v.sheets.map((s) => (s.id === sheet.id ? mutator(s) : s)),
    }));
  }

  function validationIdForColumn(currentSheet, columnId) {
    return (currentSheet.validations || []).find((v) => String(v.columnId) === String(columnId))?.id;
  }

  async function updateCurrentSheetContent(patch) {
    if (!sheet) return;
    try {
      if (isPublishedContentEditable) {
        if (!Object.prototype.hasOwnProperty.call(patch, 'title')) return;
        await api.core.templateVersions.updatePublishedContent(version.id, {
          sheets: [{ sheetId: sheet.id, title: patch.title }],
        });
      } else if (isDraft) {
        await api.core.templateVersions.updateSheet(version.id, sheet.id, {
          title: patch.title,
        });
      } else {
        return;
      }
      updateSheet((s) => ({ ...s, ...patch }));
    } catch (e) {
      alert(e.message || 'Ошибка обновления листа');
    }
  }

  async function handleAddSheet(payload) {
    try {
      const resp = await api.core.templateVersions.addSheet(version.id, {
        title: payload.title,
        orderNum: version.sheets.length + 1,
      });

      const sheetId = resp.id || nextId(version.sheets);

      const colKey = '1';
      const colResp = await api.core.templateVersions.addColumn(version.id, sheetId, {
        columnKey: colKey,
        title: 'Студент',
        columnKind: 'SYSTEM',
        width: 220,
        editable: false,
        gradingMethod: null,
        config: { source: 'student.name' },
        orderNum: 1,
      });

      updateVersion((v) => {
        const next = { ...newEmptySheet(payload.title), id: sheetId };
        next.columns[0] = { ...next.columns[0], id: colResp.id, columnKey: colKey, order: 1 };
        return { ...v, sheets: [...v.sheets, next] };
      });
      setTimeout(() => {
        setSelectedSheetId(sheetId);
      }, 0);
      setModal(null);
    } catch (e) {
      alert(e.message || 'Ошибка добавления листа');
    }
  }

  async function handleAddColumn(column) {
    try {
      const newOrderNum = (sheet.columns?.length || 0) + 1;
      const existingKeys = (sheet.columns || [])
        .map((c) => Number(c.columnKey))
        .filter((n) => Number.isFinite(n));
      const nextKeyNum = existingKeys.length > 0 ? Math.max(...existingKeys) + 1 : 1;
      const generatedKey = column.columnKey || String(nextKeyNum);
      const isReadOnlyKind = column.kind === 'INDICATOR' || column.kind === 'SYSTEM';
      const resp = await api.core.templateVersions.addColumn(version.id, sheet.id, {
        columnKey: generatedKey,
        title: column.title,
        columnKind: column.kind,
        width: column.width,
        ...(isReadOnlyKind ? {} : { editable: column.editable }),
        gradingMethod: column.gradingMethod,
        config: column.config,
        orderNum: newOrderNum,
      });
      updateSheet((s) => addColumnToSheet(s, {
        ...column,
        columnKey: generatedKey,
        id: resp.id,
        order: resp.orderNum ?? newOrderNum,
      }));

      setModal(null);
      setTimeout(() => {
        setSelection({ type: 'column', id: resp.id });
      }, 40);
    } catch (e) {
      alert(e.message || 'Ошибка добавления столбца');
    }
  }

  async function handleAddGroup(payload) {
    try {
      const resp = await api.core.templateVersions.addColumnGroup(version.id, sheet.id, {
        title: payload.title,
        primaryColumnId: payload.columnIds?.[0],
        columnIds: payload.columnIds,
        collapsedByDefault: payload.collapsedByDefault,
        orderNum: (sheet.groups?.length || 0) + 1,
      });
      updateSheet((s) => ({
        ...s,
        groups: [...(s.groups || []), { ...payload, id: resp.id, primaryColumnId: payload.columnIds?.[0] }],
      }));
      setModal(null);
    } catch (e) {
      alert(e.message || 'Ошибка добавления группы');
    }
  }

  async function handleAddRule(ruleKind, columnIds) {
    try {
      const promises = columnIds.map(async (colId) => {
        const base = defaultCellRule(ruleKind, colId);
        let resp;
        if (ruleKind === 'formatting') {
          resp = await api.core.templateVersions.addFormatting(version.id, sheet.id, base.columnId, {
            scope: base.scope,
            dateFormat: null,
            fontFamily: null,
            fontSize: null,
            textColor: base.textColor || null,
            backgroundColor: base.backgroundColor || null,
            bold: base.bold ?? null,
            italic: base.italic ?? null,
            horizontalAlign: base.horizontalAlign,
            verticalAlign: base.verticalAlign,
            wrapText: base.wrapText ?? null,
          });
          return {
            id: resp.id,
            columnId: base.columnId,
            scope: resp.scope ?? base.scope,
            bold: resp.bold ?? base.bold,
            italic: resp.italic ?? base.italic,
            backgroundColor: resp.backgroundColor ?? base.backgroundColor ?? null,
            textColor: resp.textColor ?? base.textColor ?? null,
            horizontalAlign: resp.horizontalAlign ?? base.horizontalAlign,
            verticalAlign: resp.verticalAlign ?? base.verticalAlign,
            wrapText: resp.wrapText ?? base.wrapText,
          };
        } else if (ruleKind === 'conditional') {
          const existing = (sheet.conditional || []).filter((r) => r.columnId === colId);
          const nextPriority = existing.length > 0 ? Math.max(...existing.map((r) => r.priority ?? 0)) + 1 : 1;
          resp = await api.core.templateVersions.addConditionalFormatting(version.id, sheet.id, base.columnId, {
            applyTo: 'CELL',
            conditionType: base.conditionType,
            conditionValue: base.conditionValue,
            textColor: base.textColor || null,
            backgroundColor: base.backgroundColor || null,
            bold: base.bold ?? null,
            italic: base.italic ?? null,
            strikethrough: base.strikethrough ?? null,
            priority: nextPriority,
          });
          return {
            id: resp.id,
            columnId: base.columnId,
            applyTo: 'CELL',
            conditionType: resp.conditionType ?? base.conditionType,
            conditionValue: resp.conditionValue ?? base.conditionValue,
            backgroundColor: resp.backgroundColor ?? base.backgroundColor ?? null,
            textColor: resp.textColor ?? base.textColor ?? null,
            bold: resp.bold ?? base.bold,
            italic: resp.italic ?? base.italic,
            strikethrough: resp.strikethrough ?? base.strikethrough,
            priority: resp.priority ?? nextPriority,
          };
        }
        throw new Error(`Неизвестный тип правила: ${ruleKind}`);
      });

      const results = await Promise.allSettled(promises);
      const createdRules = results.filter(r => r.status === 'fulfilled').map(r => r.value);
      const errors = results.filter(r => r.status === 'rejected');
      errors.forEach((r) => console.error('[handleAddRule] rejected:', r.reason));

      if (createdRules.length > 0) {
        updateSheet((s) => ({ ...s, [ruleKind]: [...(s[ruleKind] || []), ...createdRules] }));
        setSelection({ type: 'rule', id: createdRules[0].id, ruleKind });
        setModal(null);
      }
      if (errors.length > 0) {
        alert(`Создано: ${createdRules.length}. Ошибок: ${errors.length}.\n${errors[0].reason?.message || errors[0].reason}`);
      }
    } catch (e) {
      console.error('[handleAddRule] unexpected:', e);
      alert(e.message || 'Ошибка добавления оформления');
    }
  }

  async function updateColumn(columnId, patch) {
    try {
      const payload = { ...patch };
      if ('width' in patch) payload.setWidth = true;
      if ('gradingMethod' in patch) payload.setGradingMethod = true;
      if ('config' in patch) payload.setConfig = true;
      if ('config' in patch && patch.config?.dataType !== undefined) {
        payload.dataType = patch.config.dataType;
        payload.setDataType = true;
      }
      if (isPublishedContentEditable) {
        await api.core.templateVersions.updatePublishedContent(version.id, {
          columns: [{ sheetId: sheet.id, columnId, ...payload }],
        });
      } else if (isDraft) {
        await api.core.templateVersions.updateColumn(version.id, sheet.id, columnId, payload);
      } else {
        return;
      }
      updateSheet((s) => ({
        ...s,
        columns: s.columns.map((c) => (c.id === columnId ? { ...c, ...patch } : c)),
      }));
    } catch (e) {
      alert(e.message || 'Ошибка обновления столбца');
    }
  }

  function previewUpdateColumn(columnId, patch) {
    updateSheet((s) => ({
      ...s,
      columns: s.columns.map((c) => (c.id === columnId ? { ...c, ...patch } : c)),
    }));
  }

  async function upsertValidation(columnId, rule) {
    try {
      const payload = {
        inputType: rule.inputType,
        editable: rule.editable ?? true,
        required: rule.required ?? false,
        options: rule.options ?? null,
        defaultValue: rule.defaultValue ?? null,
        errorMessage: rule.errorMessage ?? null,
        minValue: null,
        maxValue: null,
      };
      let resp = null;
      if (isPublishedContentEditable) {
        await api.core.templateVersions.updatePublishedContent(version.id, {
          validations: [{ sheetId: sheet.id, columnId, rule: payload }],
        });
      } else if (isDraft) {
        resp = await api.core.templateVersions.setValidation(version.id, sheet.id, columnId, payload);
      } else {
        return;
      }
      const newRule = {
        id: resp?.id ?? validationIdForColumn(sheet, columnId),
        columnId,
        inputType: resp?.inputType ?? rule.inputType,
        editable: resp?.editable ?? rule.editable ?? true,
        required: resp?.required ?? rule.required ?? false,
        options: resp?.options ?? rule.options ?? null,
        defaultValue: resp?.defaultValue ?? null,
        errorMessage: resp?.errorMessage ?? null,
      };
      updateSheet((s) => {
        const existing = (s.validations || []).find((v) => v.columnId === columnId);
        return {
          ...s,
          validations: existing
            ? s.validations.map((v) => (v.columnId === columnId ? newRule : v))
            : [...(s.validations || []), newRule],
        };
      });
    } catch (e) {
      alert(e.message || 'Ошибка обновления валидации');
    }
  }

  async function handleMoveColumn(columnId, direction) {
    const updatedSheet = moveColumn(sheet, columnId, direction);
    if (updatedSheet === sheet) return;

    updateSheet((s) => updatedSheet);

    try {
      const movedCol = updatedSheet.columns.find(c => c.id === columnId);
      const otherCol = updatedSheet.columns.find(c => c.order === (direction === 'up' ? movedCol.order + 1 : movedCol.order - 1));

      if (movedCol) {
        await api.core.templateVersions.updateColumn(version.id, sheet.id, movedCol.id, { orderNum: movedCol.order, setOrderNum: true });
      }
      if (otherCol) {
        await api.core.templateVersions.updateColumn(version.id, sheet.id, otherCol.id, { orderNum: otherCol.order, setOrderNum: true });
      }
    } catch (e) {
      alert(e.message || 'Ошибка перемещения столбца на сервере');
    }
  }

  async function deleteColumn(columnId) {
    try {
      await api.core.templateVersions.removeColumn(version.id, sheet.id, columnId);
      updateSheet((s) => ({
        ...s,
        columns: s.columns.filter((c) => c.id !== columnId),
        groups: (s.groups || []).map((g) => ({ ...g, columnIds: g.columnIds.filter((x) => x !== columnId) })),
        validations: (s.validations || []).filter((v) => v.columnId !== columnId),
        formatting: (s.formatting || []).filter((v) => v.columnId !== columnId),
        conditional: (s.conditional || []).filter((v) => v.columnId !== columnId),
        formulas: (s.formulas || []).filter((v) => v.targetColumnId !== columnId),
      }));
    } catch (e) {
      alert(e.message || 'Ошибка удаления столбца');
    }
  }

  async function updateGroup(groupId, patch) {
    updateSheet((s) => ({
      ...s,
      groups: s.groups.map((g) => (g.id === groupId ? { ...g, ...patch } : g)),
    }));
    if (!structuralReadOnly && sheet) {
      try {
        await api.core.templateVersions.updateColumnGroup(version.id, sheet.id, groupId, {
          title: patch.title ?? null,
          collapsedByDefault: patch.collapsedByDefault ?? null,
          columnIds: patch.columnIds ?? null,
          primaryColumnId: patch.columnIds?.[0] ?? null,
        });
      } catch (e) {
        console.error('[updateGroup] failed to persist:', e.message);
      }
    }
  }
  async function deleteGroup(groupId) {
    updateSheet((s) => ({ ...s, groups: s.groups.filter((g) => g.id !== groupId) }));
    if (!structuralReadOnly && sheet) {
      try {
        await api.core.templateVersions.deleteColumnGroup(version.id, sheet.id, groupId);
      } catch (e) {
        console.error('[deleteGroup] failed to persist:', e.message);
      }
    }
  }

  async function updateRule(ruleKind, ruleId, patch) {
    const currentRule = (sheet[ruleKind] || []).find((r) => r.id === ruleId);
    if (!currentRule) return;
    if (isPublishedContentEditable) {
      if (Object.keys(patch).some((key) => key === 'columnId')) return;
    }
    const nextRule = { ...currentRule, ...patch };
    updateSheet((s) => ({
      ...s,
      [ruleKind]: (s[ruleKind] || []).map((r) => (r.id === ruleId ? nextRule : r)),
    }));
  }
  async function deleteRule(ruleKind, ruleId) {
    try {
      const rule = (sheet[ruleKind] || []).find((r) => r.id === ruleId);
      if (rule) {
        const colId = rule.columnId;
        if (ruleKind === 'formatting') {
          await api.core.templateVersions.removeFormatting(version.id, sheet.id, colId, ruleId);
        } else if (ruleKind === 'conditional') {
          await api.core.templateVersions.removeConditionalFormatting(version.id, sheet.id, colId, ruleId);
        }
      }
    } catch (e) {
      alert(e.message || 'Ошибка удаления оформления');
      return;
    }
    updateSheet((s) => ({ ...s, [ruleKind]: (s[ruleKind] || []).filter((r) => r.id !== ruleId) }));
  }

  async function deleteSheet(sheetId) {
    if (!window.confirm('Удалить лист? Это действие нельзя отменить.')) return;
    try {
      await api.core.templateVersions.removeSheet(version.id, sheetId);
      updateVersion((v) => ({ ...v, sheets: v.sheets.filter((s) => s.id !== sheetId) }));
      setSelectedSheetId(null);
      setSelection({ type: 'sheet' });
    } catch (e) {
      alert(e.message || 'Ошибка удаления листа');
    }
  }

  function collectIndicatorIssues() {
    const issues = [];
    (version.sheets || []).forEach((s) => {
      (s.columns || []).forEach((c) => {
        if (c.kind !== 'INDICATOR') return;
        const errors = validateIndicatorConfig(c.config || {}, s, version.sheets);
        if (errors.length === 0) return;
        issues.push({
          sheetId: s.id,
          sheetTitle: s.title,
          columnId: c.id,
          columnTitle: c.title,
          messages: errors.map((e) => e.message),
        });
      });
    });
    return issues;
  }

  async function publish() {
    const issues = collectIndicatorIssues();
    if (issues.length > 0) {
      setPublishIssues(issues);
      return;
    }
    try {
      await api.core.templateVersions.publish(version.id);
      save((current) => ({
        ...current,
        versions: current.versions.map((v) => (v.id === version.id ? { ...v, status: 'PUBLISHED' } : v)),
        templates: current.templates.map((t) =>
          t.id === template?.id
            ? { ...t, status: 'PUBLISHED', currentVersionId: version.id, updatedAt: new Date().toISOString() }
            : t
        ),
      }));
    } catch (error) {
      alert(error.message || 'Ошибка при публикации');
    }
  }

  function goToIssue(issue) {
    setSelectedSheetId(issue.sheetId);
    setSelection({ type: 'column', id: issue.columnId });
    setPublishIssues(null);
  }

  const stats = {
    sheets: version.sheets.length,
    columns: version.sheets.reduce((sum, s) => sum + s.columns.length, 0),
    rules: version.sheets.reduce(
      (sum, s) => sum + (s.validations?.length || 0) + (s.formulas?.length || 0) + (s.formatting?.length || 0) + (s.conditional?.length || 0),
      0,
    ),
  };

  return (
    <div className={`builder-shell${structuralReadOnly ? ' is-readonly' : ''}`}>
      <div className="builder-toolbar">
        <div className="bt-left">
          <IconButton icon="arrowLeft" tone="ghost" title="Назад к шаблону" onClick={() => navigate(`/templates/${template?.id || ''}`)} />
          {structuralReadOnly && (
            <span className="tag tone-warning" style={{ fontSize: 11, padding: '4px 8px', display: 'inline-flex', alignItems: 'center', gap: 4 }}>
              <Icon name="lock" size={12} /> Структура заблокирована
            </span>
          )}
          <div className="bt-title">
            <strong>{template?.title || 'Шаблон'}</strong>
            <span>
              <span className="tag tone-brand"><Icon name="layers" size={11} />v{version.number}</span>
              <Badge value={version.status} dot />
              <span className="small">{stats.sheets} листов · {stats.columns} столбцов · {stats.rules} правил</span>
            </span>
          </div>
        </div>
        <div className="bt-right">
          {!structuralReadOnly && (
            <>
              <Button icon="plus" onClick={() => setModal({ type: 'sheet' })}>Новый лист</Button>
              <Button icon="columns" onClick={() => setModal({ type: 'column' })} disabled={!sheet}>Столбец</Button>
              <Button icon="paint" onClick={() => setModal({ type: 'rule' })} disabled={!sheet}>Оформление</Button>
              <div style={{ width: 1, background: 'var(--border)', height: 26 }} />
              <Button tone="primary" icon="check" onClick={publish}>
                Опубликовать редакцию
              </Button>
            </>
          )}
          {structuralReadOnly && !template?.isSystem && (
            <>
              <span style={{ fontSize: 11, color: 'var(--text-muted)', whiteSpace: 'nowrap' }}>
                Контент можно править здесь, структуру — через новую редакцию
              </span>
              <Button tone="primary" icon="plus" onClick={createNewRevision} disabled={creatingFrom}>
                {creatingFrom ? 'Создаём…' : 'Создать новую редакцию'}
              </Button>
            </>
          )}
          {structuralReadOnly && template?.isSystem && (
            <span style={{ fontSize: 11, color: 'var(--text-muted)', whiteSpace: 'nowrap' }}>
              Системный шаблон — вернитесь в список и нажмите «Скопировать как мой»
            </span>
          )}
        </div>
        {template?.isSystem && version.status === 'PUBLISHED' && (
          <div style={{ flexBasis: '100%', padding: '0 0 6px' }}>
            <Alert tone="info" title="Системный шаблон">
              <span>
                Это системный шаблон, защищённый от изменений. Чтобы внести правки — вернитесь в список шаблонов и нажмите «Скопировать как мой».
              </span>
            </Alert>
          </div>
        )}
        {structuralReadOnly && !template?.isSystem && (
          <div style={{ flexBasis: '100%', padding: '0 0 6px' }}>
            <Alert tone="info" title="Шаблон опубликован">
              <span>
                Названия и настройки можно изменять прямо здесь. Для добавления листов или столбцов — создайте новую редакцию.
              </span>
            </Alert>
          </div>
        )}
        {orphanCount > 0 && !structuralReadOnly && (
          <div style={{ flexBasis: '100%', padding: '0 0 6px' }}>
            <Alert tone="warning" title={`Найдено ${orphanCount} правил оформления без привязки`}>
              <span>
                Некоторые правила ссылаются на удалённые столбцы. Они выделены красным в панели структуры слева. Переназначьте им столбцы или удалите их.
              </span>
            </Alert>
          </div>
        )}
      </div>

      <div className="builder-body">
        <aside className="builder-panel left">
          <div className="bp-head">
            <h3><Icon name="list" size={14} /> Структура</h3>
          </div>
          <div className="bp-body">
            <StructurePanel
              sheet={sheet}
              selection={selection}
              onSelect={setSelection}
              onAddColumn={() => setModal({ type: 'column' })}
              onAddRule={() => setModal({ type: 'rule' })}
              onAddGroup={() => setModal({ type: 'group' })}
              onDeleteColumn={deleteColumn}
              onDeleteRule={deleteRule}
              onDeleteGroup={deleteGroup}
              readOnly={structuralReadOnly}
              rulesReadOnly={contentReadOnly}
              onMoveColumn={handleMoveColumn}
            />
          </div>
        </aside>

        <main className="builder-panel center">
          <div className="bp-head">
            <h3>
              <Icon name="sheet" size={14} />
              {sheet?.title || 'Лист'}
            </h3>
          </div>
          <div
            className="bp-body"
            style={{ background: 'var(--page)' }}
            onClick={(e) => {
              const t = e.target;
              if (
                t === e.currentTarget ||
                (t.classList && (t.classList.contains('canvas-wrap') || t.classList.contains('canvas-inner')))
              ) {
                setSelection({ type: 'sheet' });
              }
            }}
          >
            <SheetCanvas
              sheet={sheet}
              allSheets={version?.sheets || []}
              selection={selection}
              onSelect={setSelection}
              onAddColumn={() => setModal({ type: 'column' })}
              readOnly={structuralReadOnly}
              zoom={zoom}
              onZoomChange={handleZoomChange}
            />
          </div>
        </main>

        <aside className="builder-panel right">
          <div className="bp-head">
            <h3><Icon name="settings" size={14} /> Настройки</h3>
            <span className="small" style={{ fontFamily: 'var(--font-mono)' }}>
              {selection?.type === 'sheet' && 'Лист'}
              {selection?.type === 'column' && 'Столбец'}
              {selection?.type === 'group' && 'Группировка'}
              {selection?.type === 'rule' && 'Правило'}
            </span>
          </div>
          <div className="bp-body">
            <InspectorPanel
              sheet={sheet}
              selection={selection}
              onSelect={setSelection}
              onUpdateSheet={updateCurrentSheetContent}
              onUpdateColumn={updateColumn}
              onPreviewUpdateColumn={contentReadOnly ? null : previewUpdateColumn}
              onUpdateGroup={updateGroup}
              onUpdateRule={updateRule}
              onDeleteColumn={deleteColumn}
              onDeleteGroup={deleteGroup}
              onDeleteRule={deleteRule}
              readOnly={contentReadOnly}
              structuralReadOnly={structuralReadOnly}
              rulesReadOnly={contentReadOnly}
              allSheets={version.sheets}
              onUpsertValidation={contentReadOnly ? null : upsertValidation}
            />
          </div>
        </aside>
      </div>

      <div className="sheet-tabs">
        {version.sheets.map((s) => {
          const isActive = sheet?.id === s.id;
          return (
            <button
              key={s.id}
              type="button"
              className={`sheet-tab ${isActive ? 'active' : ''}`}
              onClick={() => { setSelectedSheetId(s.id); setSelection({ type: 'sheet' }); }}
            >
              <span className="st-icon"><Icon name="sheet" size={14} /></span>
              {s.title}
              <span className="small" style={{ fontFamily: 'var(--text-mono)', color: 'var(--text-muted)' }}>
                {s.columns.length}
              </span>
              {isActive && !structuralReadOnly && (
                <span
                  role="button"
                  tabIndex={0}
                  onClick={(event) => { event.stopPropagation(); deleteSheet(s.id); }}
                  style={{ marginLeft: 4, color: 'var(--text-soft)', cursor: 'pointer', display: 'inline-flex' }}
                  title="Удалить лист"
                >
                  <Icon name="close" size={12} />
                </span>
              )}
            </button>
          );
        })}
        {!structuralReadOnly && (
          <button type="button" className="sheet-add-btn" onClick={() => setModal({ type: 'sheet' })}>
            <Icon name="plus" size={14} /> Лист
          </button>
        )}
      </div>

      {!structuralReadOnly && modal?.type === 'sheet' && <NewSheetModal onClose={() => setModal(null)} onSave={handleAddSheet} />}
      {!structuralReadOnly && modal?.type === 'column' && sheet && <NewColumnModal sheet={sheet} onClose={() => setModal(null)} onSave={handleAddColumn} />}
      {!contentReadOnly && modal?.type === 'rule' && sheet && <NewRuleModal sheet={sheet} onClose={() => setModal(null)} onSave={handleAddRule} />}
      {!structuralReadOnly && modal?.type === 'group' && sheet && <NewGroupModal sheet={sheet} onClose={() => setModal(null)} onSave={handleAddGroup} />}

      {publishIssues && publishIssues.length > 0 && (
        <Modal
          title="Не готово к публикации"
          description={`Исправьте ${publishIssues.length} ${publishIssues.length === 1 ? 'проблему' : 'проблем'} в итоговых показателях и попробуйте снова.`}
          onClose={() => setPublishIssues(null)}
          footer={<Button onClick={() => setPublishIssues(null)}>Закрыть</Button>}
        >
          <div style={{ display: 'grid', gap: 8 }}>
            {publishIssues.map((issue) => (
              <div
                key={`${issue.sheetId}-${issue.columnId}`}
                style={{
                  border: '1px solid var(--border)',
                  borderRadius: 8,
                  padding: 10,
                  background: 'var(--surface)',
                  display: 'grid',
                  gap: 4,
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                  <strong style={{ fontSize: 13 }}>
                    Лист «{issue.sheetTitle}» · столбец «{issue.columnTitle}»
                  </strong>
                  <Button size="sm" tone="primary" icon="arrowLeft" onClick={() => goToIssue(issue)}>
                    Перейти
                  </Button>
                </div>
                <ul style={{ margin: 0, paddingLeft: 18, fontSize: 12, color: 'var(--danger-500)' }}>
                  {issue.messages.map((m, i) => <li key={i}>{m}</li>)}
                </ul>
              </div>
            ))}
          </div>
        </Modal>
      )}
    </div>
  );
}
