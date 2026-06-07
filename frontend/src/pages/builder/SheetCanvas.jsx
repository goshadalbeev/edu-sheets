import React, { useMemo, useRef, useEffect, useState, useCallback } from 'react';
import { label, metaDictionary } from '../../shared/constants';
import { EmptyState, Button } from '../../shared/ui';
import { Icon } from '../../shared/icons';
import {
  STUDENT_PROFILES,
  generateMockValue,
  evaluateIndicator,
  resolveCellAppearance,
  topologicallySortIndicators,
} from './utils';

export function SheetCanvas({ sheet, selection, onSelect, onAddColumn, readOnly = false, zoom = 1, onZoomChange, allSheets = [] }) {
  const wrapRef = useRef(null);
  const mainScrollRef = useRef(null);
  const bottomScrollRef = useRef(null);
  const syncing = useRef(false);
  const [innerWidth, setInnerWidth] = useState(0);

  const clampZoom = (z) => Math.max(0.5, Math.min(1.5, +parseFloat(z).toFixed(2)));

  const zoomIn  = useCallback(() => onZoomChange?.(clampZoom(zoom + 0.1)), [zoom, onZoomChange]);
  const zoomOut = useCallback(() => onZoomChange?.(clampZoom(zoom - 0.1)), [zoom, onZoomChange]);
  const resetZoom = useCallback(() => onZoomChange?.(1), [onZoomChange]);
  const fitZoom = useCallback(() => {
    if (!wrapRef.current || !mainScrollRef.current) return;
    const cw = wrapRef.current.offsetWidth - 2;
    const sw = mainScrollRef.current.scrollWidth;
    if (sw > 0) onZoomChange?.(clampZoom(Math.min(1, cw / sw)));
  }, [onZoomChange]);

  useEffect(() => {
    const el = wrapRef.current;
    if (!el) return;
    const handler = (e) => {
      if (!e.ctrlKey) return;
      if (e.key === '=' || e.key === '+') { e.preventDefault(); zoomIn(); }
      else if (e.key === '-') { e.preventDefault(); zoomOut(); }
      else if (e.key === '0') { e.preventDefault(); resetZoom(); }
    };
    el.addEventListener('keydown', handler);
    return () => el.removeEventListener('keydown', handler);
  }, [zoomIn, zoomOut, resetZoom]);

  useEffect(() => {
    const el = mainScrollRef.current;
    if (!el) return;
    const obs = new ResizeObserver(() => {
      if (mainScrollRef.current) setInnerWidth(mainScrollRef.current.scrollWidth);
    });
    obs.observe(el);
    return () => obs.disconnect();
  }, []);

  const syncFromMain = useCallback(() => {
    if (syncing.current || !bottomScrollRef.current || !mainScrollRef.current) return;
    syncing.current = true;
    bottomScrollRef.current.scrollLeft = mainScrollRef.current.scrollLeft;
    syncing.current = false;
  }, []);

  const syncFromBottom = useCallback(() => {
    if (syncing.current || !bottomScrollRef.current || !mainScrollRef.current) return;
    syncing.current = true;
    mainScrollRef.current.scrollLeft = bottomScrollRef.current.scrollLeft;
    syncing.current = false;
  }, []);

  if (!sheet) {
    return (
      <div className="canvas-wrap" ref={wrapRef}>
        <div className="canvas-inner">
          <div className="canvas-empty">
            <EmptyState icon="sheet" title="Выберите лист" description="Слева в структуре выберите существующий лист или добавьте новый." />
          </div>
        </div>
      </div>
    );
  }

  if (!sheet.columns.length) {
    return (
      <div className="canvas-wrap" ref={wrapRef}>
        <div className="canvas-inner">
          <div className="canvas-empty">
            <EmptyState
              icon="columns"
              title="В листе ещё нет столбцов"
              description="Добавьте первый столбец — вид контроля, занятие или итоговый показатель."
              action={readOnly ? null : <Button tone="primary" icon="plus" onClick={onAddColumn}>Добавить столбец</Button>}
            />
          </div>
        </div>
      </div>
    );
  }

  const columns = [...sheet.columns].sort((a, b) => (a.order ?? a.id) - (b.order ?? b.id));
  const groups = sheet.groups || [];
  const hasGroupRow = groups.length > 0;

  const columnGroupMap = new Map();
  groups.forEach((group) => {
    group.columnIds.forEach((cid) => columnGroupMap.set(cid, group));
  });

  function isSelected(type, id) {
    return selection?.type === type && String(selection.id) === String(id);
  }

  const selectedColumn = selection?.type === 'column'
    ? sheet.columns.find((c) => String(c.id) === String(selection.id))
    : null;

  const highlightedSourceIds = new Set();

  if (selectedColumn?.kind === 'INDICATOR') {
    (selectedColumn.config?.sourceColumnIds || []).forEach((id) => highlightedSourceIds.add(id));
  } else if (selection?.type === 'rule' && selection?.ruleKind === 'formulas') {
    const selRule = (sheet.formulas || []).find((f) => String(f.id) === String(selection.id));
    if (selRule) {
      (selRule.dependencyColumnIds || []).forEach((id) => highlightedSourceIds.add(id));
    }
  }

  const highlightedIndicatorIds = selectedColumn && selectedColumn.kind !== 'INDICATOR'
    ? new Set(
      sheet.columns
        .filter((c) => c.kind === 'INDICATOR' && (c.config?.sourceColumnIds || []).includes(selectedColumn.id))
        .map((c) => c.id),
    )
    : new Set();

  const formulaTargets = new Set((sheet.formulas || []).map((f) => f.targetColumnId));

  const validationsByColumnId = useMemo(
    () => new Map((sheet.validations || []).map((v) => [String(v.columnId), v])),
    [sheet.validations]
  );

  const allValidationsByColumnId = useMemo(() => {
    const map = new Map((sheet.validations || []).map((v) => [String(v.columnId), v]));
    (allSheets || []).forEach((s) => {
      (s.validations || []).forEach((v) => map.set(String(v.columnId), v));
    });
    return map;
  }, [allSheets, sheet.validations]);

  const rowsData = useMemo(() => {
    const indicatorColumns = columns.filter((c) => c.kind === 'INDICATOR');
    const orderedIndicators = topologicallySortIndicators(indicatorColumns);

    const sourceMeta = new Map();
    columns.forEach((c) => {
      sourceMeta.set(Number(c.id), {
        required: c.config?.required,
        minScore: c.config?.minScore,
        weight: c.config?.weight,
        kind: c.kind,
      });
    });

    const otherSheets = (allSheets || []).filter((s) => String(s.id) !== String(sheet?.id));
    otherSheets.forEach((s) => {
      (s.columns || []).forEach((c) => {
        sourceMeta.set(Number(c.id), {
          required: c.config?.required,
          minScore: c.config?.minScore,
          weight: c.config?.weight,
          kind: c.kind,
        });
      });
    });

    const columnIdSet = new Set(columns.map((c) => Number(c.id)));

    return STUDENT_PROFILES.map((profile) => {
      const values = new Map();
      const indicatorResults = new Map();

      columns.forEach((column) => {
        if (column.kind === 'INDICATOR') return;
        values.set(Number(column.id), generateMockValue(column, profile, {
          validation: validationsByColumnId.get(String(column.id)),
        }));
      });

      otherSheets.forEach((otherSheet) => {
        (otherSheet.columns || []).forEach((column) => {
          if (column.kind === 'INDICATOR') return;
          values.set(Number(column.id), generateMockValue(column, profile, {
            validation: allValidationsByColumnId.get(String(column.id)),
          }));
        });
      });

      otherSheets.forEach((otherSheet) => {
        const otherColumns = (otherSheet.columns || []);
        const otherIndicators = topologicallySortIndicators(otherColumns.filter((c) => c.kind === 'INDICATOR'));
        otherIndicators.forEach((indicatorCol) => {
          const result = evaluateIndicator(indicatorCol.config || {}, {
            sourceValues: values,
            indicatorValues: new Map(
              Array.from(indicatorResults.entries()).map(([id, r]) => [id, r.value]),
            ),
            sourceMeta,
          });
          indicatorResults.set(Number(indicatorCol.id), result);
          values.set(Number(indicatorCol.id), result.value);
        });
      });

      orderedIndicators.forEach((indicatorCol) => {
        const srcIds = indicatorCol.config?.sourceColumnIds || [];
        const allCrossSheet = srcIds.length > 0 && srcIds.every((id) => !columnIdSet.has(Number(id)));
        if (allCrossSheet && otherSheets.length === 0) {
          const placeholder = { value: null, display: '↗ ведомость', warnings: ['Источники с другого листа — данные не рассчитываются в превью'] };
          indicatorResults.set(Number(indicatorCol.id), placeholder);
          values.set(Number(indicatorCol.id), null);
          return;
        }
        const result = evaluateIndicator(indicatorCol.config || {}, {
          sourceValues: values,
          indicatorValues: new Map(
            Array.from(indicatorResults.entries()).map(([id, r]) => [id, r.value]),
          ),
          sourceMeta,
        });
        indicatorResults.set(Number(indicatorCol.id), result);
        values.set(Number(indicatorCol.id), result.value);
      });

      return { profile, values, indicatorResults };
    });
  }, [columns, sheet.conditional, sheet.formatting, sheet.validations, sheet.formulas, validationsByColumnId, allValidationsByColumnId, allSheets, sheet?.id]);

  const indicatorScaleById = useMemo(() => {
    const map = new Map();
    const allColumnsMap = new Map(columns.map((c) => [String(c.id), c]));
    (allSheets || []).filter((s) => String(s.id) !== String(sheet?.id)).forEach((s) => {
      (s.columns || []).forEach((c) => allColumnsMap.set(String(c.id), c));
    });
    columns.filter((c) => c.kind === 'INDICATOR').forEach((col) => {
      const type = col.config?.indicatorType;
      const srcIds = col.config?.sourceColumnIds || [];
      if (type === 'TOTAL_SCORE') {
        const sum = srcIds.reduce((acc, id) => {
          const src = allColumnsMap.get(String(id));
          return acc + (Number(src?.config?.maxScore) || 0);
        }, 0);
        map.set(Number(col.id), sum > 0 ? sum : 100);
      } else if (type === 'AVERAGE_SCORE') {
        const maxes = srcIds
          .map((id) => {
            const src = allColumnsMap.get(String(id));
            return Number(src?.config?.maxScore) || 0;
          })
          .filter((x) => x > 0);
        map.set(Number(col.id), maxes.length ? Math.max(...maxes) : 100);
      } else if (type === 'ATTENDANCE_RATE') {
        map.set(Number(col.id), 100);
      }
    });
    return map;
  }, [columns, allSheets, sheet?.id]);

  const cellAppearance = useMemo(() => {
    const perRow = rowsData.map(({ values, indicatorResults }) => {
      const rowStyle = {};
      const rowClassNames = new Set();
      const perColumn = columns.map((column) => {
        const columnId = Number(column.id);
        const value = values.get(columnId);
        const indicatorResult = indicatorResults.get(columnId) || null;
        const appearance = resolveCellAppearance({
          column,
          value,
          sheet,
          scope: 'DATA',
          indicatorResult,
          autoColorizeOpts: { maxScale: indicatorScaleById.get(columnId), gradingMethod: column.gradingMethod },
          validation: validationsByColumnId.get(String(column.id)) || null,
        });
        Object.assign(rowStyle, appearance.rowStyle);
        if (appearance.rowClassName) rowClassNames.add(appearance.rowClassName);
        return appearance;
      });
      return { rowStyle, rowClassName: Array.from(rowClassNames).join(' '), perColumn };
    });
    return perRow;
  }, [rowsData, columns, sheet, indicatorScaleById, validationsByColumnId]);

  const headerAppearance = useMemo(() => {
    return columns.map((column) =>
      resolveCellAppearance({
        column,
        value: column.title,
        sheet,
        scope: 'HEADER',
      }),
    );
  }, [columns, sheet]);

  return (
    <div
      className="canvas-wrap"
      ref={wrapRef}
      tabIndex={0}
      onClick={(e) => { if (e.target === e.currentTarget) onSelect?.({ type: 'sheet' }); }}
    >
      <div className="canvas-zoom-bar">
        <button type="button" className="icon-btn" title="Уменьшить (Ctrl+−)" onClick={zoomOut}>−</button>
        <button
          type="button"
          className="icon-btn"
          title="Сбросить масштаб (Ctrl+0)"
          onClick={resetZoom}
          style={{ minWidth: 38, fontVariantNumeric: 'tabular-nums' }}
        >
          {Math.round(zoom * 100)}%
        </button>
        <button type="button" className="icon-btn" title="Увеличить (Ctrl+=)" onClick={zoomIn}>+</button>
        <button type="button" className="icon-btn" title="По ширине" onClick={fitZoom} style={{ fontSize: 11 }}>⤢ По ширине</button>
      </div>

      <div
        className="canvas-inner"
        style={{ '--zoom': zoom }}
        onClick={(e) => { if (e.target === e.currentTarget) onSelect?.({ type: 'sheet' }); }}
      >
        <div className="canvas-hscroll-main" ref={mainScrollRef} onScroll={syncFromMain}>
        <table className="sheet-preview">
          <thead>
            {hasGroupRow && (
              <tr>
                {columns.map((column, idx) => {
                  const group = columnGroupMap.get(column.id);
                  const prevGroup = idx > 0 ? columnGroupMap.get(columns[idx - 1].id) : null;
                  if (group && (group !== prevGroup)) {
                    const span = columns.filter((c, i) => i >= idx && columnGroupMap.get(c.id) === group).length;
                    return (
                      <th
                        key={`g-${column.id}`}
                        colSpan={span}
                        className={`group-head ${isSelected('group', group.id) ? 'selected' : ''}`}
                        onClick={() => onSelect({ type: 'group', id: group.id })}
                        style={{ cursor: 'pointer', borderTop: `3px solid var(--kind-${column.kind.toLowerCase().replace('_', '-').replace('field', '')})` }}
                      >
                        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                          <Icon name="layers" size={12} />
                          {group.title}
                        </span>
                      </th>
                    );
                  }
                  if (group && group === prevGroup) return null;
                  return <th key={`g-${column.id}`} className={`kind-${column.kind.toLowerCase().replace('_', '-').replace('field', '')}`} />;
                })}
              </tr>
            )}
            <tr>
              {columns.map((column, idx) => {
                const kindClass = `kind-${column.kind.toLowerCase().replace('_', '-').replace('field', '')}`;

                const isSystem = column.kind === 'SYSTEM';
                const isSource = highlightedSourceIds.has(column.id) && !isSystem;
                const isTarget = highlightedIndicatorIds.has(column.id);

                const headerAppr = headerAppearance[idx];
                const classes = [
                  idx === 0 ? 'sticky-col' : '',
                  kindClass,
                  isSelected('column', column.id) ? 'selected' : '',
                  isSource ? 'source-hl' : '',
                  isTarget ? 'target-hl' : '',
                  headerAppr?.className || '',
                ].filter(Boolean).join(' ');

                const visual = metaDictionary.columnKinds[column.kind];
                const validation = (sheet.validations || []).find((v) => String(v.columnId) === String(column.id));
                const hasFormula = formulaTargets.has(column.id);

                const isCrossSheetSource = isSelected('column', column.id) && column.kind === 'INDICATOR' && column.config?.indicatorType === 'SEMESTER_GRADE' && column.config?.sourceIndicatorId;

                const headerStyle = {
                  minWidth: column.width || 110,
                  cursor: 'pointer',
                  ...headerAppr?.style,
                };

                return (
                  <th
                    key={column.id}
                    className={classes}
                    style={headerStyle}
                    onClick={() => onSelect({ type: 'column', id: column.id })}
                  >
                    {isCrossSheetSource && (
                      <div style={{ position: 'absolute', top: -18, right: 0, fontSize: 10, color: 'var(--info-600)', background: 'var(--surface)', padding: '2px 6px', borderRadius: '4px 4px 0 0', border: '1px solid var(--border)', borderBottom: 'none' }}>
                        → внешний лист
                      </div>
                    )}
                    <div className="th-head">
                      <div className="th-title">
                        {visual && <Icon name={visual.icon} size={13} style={{ color: visual.color }} />}
                        {column.title}
                      </div>
                      <div className="th-meta" style={{ fontSize: 10, color: 'var(--text-muted)', fontWeight: 500 }}>
                        {column.kind === 'CONTROL' && <span>{label(column.config?.controlType, 'controlType')}</span>}
                        {column.kind === 'LESSON' && <span>{label(column.config?.lessonType, 'lessonType')}</span>}
                        {column.kind === 'INDICATOR' && <span>{label(column.config?.indicatorType, 'indicatorType')}</span>}
                        {column.kind === 'EXTRA_FIELD' && <span>{label(column.config?.dataType, 'dataType')}</span>}
                        {column.gradingMethod && (column.kind === 'CONTROL' || column.kind === 'INDICATOR') && (
                          <span>· {label(column.gradingMethod, 'gradingMethod')}</span>
                        )}
                      </div>
                      <div className="th-meta">
                        {hasFormula && <span className="tag tone-kind-indicator" title="Есть формула"><Icon name="function" size={10} />ƒ</span>}
                        {validation && <span className="tag tone-brand" title="Валидация"><Icon name="shield" size={10} /></span>}
                        {!column.editable && <span className="tag" title="Только чтение"><Icon name="eye" size={10} /></span>}
                      </div>
                    </div>
                  </th>
                );
              })}
            </tr>
          </thead>
          <tbody>
            {rowsData.map(({ profile, indicatorResults }, rowIndex) => {
              const row = cellAppearance[rowIndex];
              return (
                <React.Fragment key={rowIndex}>
                <tr
                  className={row.rowClassName}
                  style={row.rowStyle}
                >
                  {columns.map((column, idx) => {
                    const columnId = Number(column.id);
                    const appr = row.perColumn[idx];
                    const isSystem = column.kind === 'SYSTEM';
                    const isSource = highlightedSourceIds.has(column.id) && !isSystem;
                    const isTarget = highlightedIndicatorIds.has(column.id);
                    const indicatorResult = indicatorResults.get(columnId);
                    const titleParts = [];
                    if (appr.warnings?.length) titleParts.push(...appr.warnings);
                    if (indicatorResult?.factValue != null) {
                      titleParts.push(`Факт: ${indicatorResult.factValue}${indicatorResult.threshold != null ? ` / порог ${indicatorResult.threshold}` : ''}`);
                    }
                    if (column.kind === 'SYSTEM' && profile.label) {
                      titleParts.push(`Профиль: ${profile.label}`);
                    }

                    const classes = [
                      idx === 0 ? 'sticky-col' : '',
                      isSelected('column', column.id) ? 'selected' : '',
                      column.kind === 'CONTROL' || column.kind === 'INDICATOR' ? 'num' : '',
                      isSource ? 'source-hl' : '',
                      isTarget ? 'target-hl' : '',
                      appr.className || '',
                    ].filter(Boolean).join(' ');

                    const displayValue = appr.displayValue;
                    const hasFormula = formulaTargets.has(column.id);

                    const content = column.kind === 'LESSON' && displayValue === '✓'
                      ? <span className="check-mark">✓</span>
                      : (column.kind === 'INDICATOR' && hasFormula
                        ? <span className="formula-mark">ƒ {displayValue}</span>
                        : displayValue);
                    const tdStyle = appr.chipIsolated
                      ? (() => { const s = { ...appr.style }; delete s.backgroundColor; delete s.color; return s; })()
                      : appr.style;

                    const cellContent = appr.chipIsolated && displayValue != null && displayValue !== ''
                      ? (
                        <span
                          className="sheet-chip"
                          style={{
                            background: appr.chipOption?.color || 'var(--surface-2)',
                            color: appr.chipOption?.textColor || 'var(--text)',
                            borderColor: appr.chipOption?.textColor || 'transparent',
                          }}
                        >{content}</span>
                      )
                      : content;

                    return (
                      <td
                        key={column.id}
                        className={classes}
                        style={tdStyle}
                        title={titleParts.join(' · ') || undefined}
                      >
                        <span className="cell-content">
                          {cellContent}
                          {appr.badge && <span className="cell-badge" aria-hidden>{appr.badge}</span>}
                        </span>
                      </td>
                    );
                  })}
                </tr>
                {rowIndex === 0 && columns.some((c) => c.config?.attemptLog?.enabled) && (() => {
                  const enabledCols = columns
                    .filter(c => c.config?.attemptLog?.enabled)
                    .sort((a, b) => (a.order ?? a.id) - (b.order ?? b.id));
                  const maxAttempts = Math.max(...enabledCols.map(c => c.config.attemptLog.maxAttempts || 10));
                  const previewRows = Math.min(maxAttempts, 3);
                  const hiddenCount = maxAttempts - previewRows;
                  const globalTemplate = enabledCols[0]?.config?.attemptLog?.slotLabelTemplate || 'Итерация {n}';
                  const globalPrefix = globalTemplate.replace(/\s*\{n\}.*$/, '').trim() || 'Итерация';
                  return (
                    <>
                      {Array.from({ length: previewRows }, (_, i) => i + 1).map((n) => (
                        <tr key={`attempt-preview-${n}`} style={{ opacity: 0.6, background: 'var(--surface-2, #f5f5f5)' }}>
                          {columns.map((col, idx) => {
                            const isAttemptCol = col.config?.attemptLog?.enabled;
                            const colMax = isAttemptCol ? (col.config.attemptLog.maxAttempts || 10) : 0;
                            const isLocked = isAttemptCol && n > colMax;
                            return (
                              <td
                                key={col.id}
                                className={idx === 0 ? 'sticky-col' : ''}
                                style={{
                                  fontSize: '0.8em',
                                  color: isAttemptCol && !isLocked ? 'var(--text)' : 'var(--text-muted, #999)',
                                  background: (!isAttemptCol || isLocked)
                                    ? 'repeating-linear-gradient(45deg,transparent,transparent 3px,rgba(0,0,0,.04) 3px,rgba(0,0,0,.04) 6px)'
                                    : undefined,
                                  cursor: 'default',
                                }}
                              >
                                <span className="cell-content">
                                  {idx === 0 ? globalTemplate.replace('{n}', String(n)) : '—'}
                                </span>
                              </td>
                            );
                          })}
                        </tr>
                      ))}
                      {hiddenCount > 0 && (
                        <tr style={{ fontSize: '0.75em', color: 'var(--text-muted, #999)', background: 'transparent' }}>
                          <td colSpan={columns.length} style={{ paddingLeft: 8, paddingTop: 2, paddingBottom: 4 }}>
                            <span title="В экспортированном документе здесь будет свёрнутый блок итераций">
                              ⊕ ещё {hiddenCount} {globalPrefix.toLowerCase()} (свёрнуты)
                            </span>
                          </td>
                        </tr>
                      )}
                    </>
                  );
                })()}
                </React.Fragment>
              );
            })}
          </tbody>
        </table>
        </div>

        <div className="canvas-hscroll-bottom" ref={bottomScrollRef} onScroll={syncFromBottom}>
          <div style={{ width: innerWidth, height: 1 }} />
        </div>
      </div>
    </div>
  );
}
