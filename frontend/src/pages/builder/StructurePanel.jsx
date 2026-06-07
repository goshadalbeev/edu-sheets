import React from 'react';
import { Icon } from '../../shared/icons';
import { label, metaDictionary } from '../../shared/constants';
import { IconButton } from '../../shared/ui';
import { isRuleOrphan } from './utils';

function TreeSection({ title, count, onAdd, children }) {
  return (
    <>
      <div className="tree-section">
        <span>{title}{count !== undefined && ` · ${count}`}</span>
        {onAdd && (
          <button type="button" onClick={onAdd}>
            <Icon name="plus" size={12} /> добавить
          </button>
        )}
      </div>
      {children}
    </>
  );
}

function ChevronToggle({ open, onToggle }) {
  return (
    <button
      type="button"
      className="chev"
      onClick={(event) => {
        event.stopPropagation();
        onToggle();
      }}
    >
      <Icon name={open ? 'chevronDown' : 'chevronRight'} size={12} />
    </button>
  );
}

function TreeLeaf({ icon, iconColor, label, selected, onSelect, onDelete, indent = 0, meta, badge, rightSlot, actionsSlot }) {
  return (
    <div
      className={`tree-node ${selected ? 'selected' : ''}`}
      onClick={(e) => { e.stopPropagation(); onSelect && onSelect(e); }}
      style={indent ? { paddingLeft: 10 + indent * 16 } : undefined}
    >
      <span className="chev" />
      <span className="icon" style={iconColor ? { color: iconColor } : undefined}>
        <Icon name={icon} size={14} />
      </span>
      <span className="label" title={label}>
        {label}
        {meta && <span style={{ color: 'var(--text-muted)', fontWeight: 400, marginLeft: 6, fontSize: 11 }}>{meta}</span>}
        {rightSlot}
      </span>
      <div style={{ display: 'flex', alignItems: 'center', gap: 6, justifySelf: 'flex-end' }}>
        {badge && <span className="small" style={{ fontFamily: 'var(--font-mono)', fontWeight: 600 }}>{badge}</span>}
        {(onDelete || actionsSlot) && (
          <span className="actions" onClick={(e) => e.stopPropagation()}>
            {actionsSlot}
            {onDelete && (
              <IconButton
                icon="trash"
                size="xs"
                tone="ghost"
                title="Удалить"
                onClick={(event) => {
                  event.stopPropagation();
                  onDelete();
                }}
              />
            )}
          </span>
        )}
      </div>
    </div>
  );
}

function TreeBranch({ icon, iconColor, label, selected, onSelect, open, onToggle, children, badge, meta, onDelete, rightSlot, indent = 0, actionsSlot }) {
  return (
    <>
      <div
        className={`tree-node ${selected ? 'selected' : ''}`}
        onClick={(e) => { e.stopPropagation(); onSelect && onSelect(e); }}
        style={indent ? { paddingLeft: 10 + indent * 16 } : undefined}
      >
        <ChevronToggle open={open} onToggle={onToggle} />
        <span className="icon" style={iconColor ? { color: iconColor } : undefined}>
          <Icon name={icon} size={14} />
        </span>
        <span className="label" title={label}>
          {label}
          {meta && <span style={{ color: 'var(--text-muted)', fontWeight: 400, marginLeft: 6, fontSize: 11 }}>{meta}</span>}
          {rightSlot}
        </span>
        <div style={{ display: 'flex', alignItems: 'center', gap: 6, justifySelf: 'flex-end' }}>
          {badge && <span className="small" style={{ fontFamily: 'var(--font-mono)', fontWeight: 600 }}>{badge}</span>}
          {(onDelete || actionsSlot) && (
            <span className="actions" onClick={(e) => e.stopPropagation()}>
              {actionsSlot}
              {onDelete && (
                <IconButton
                  icon="trash"
                  size="xs"
                  tone="ghost"
                  title="Удалить"
                  onClick={(event) => {
                    event.stopPropagation();
                    onDelete();
                  }}
                />
              )}
            </span>
          )}
        </div>
      </div>
      {open && children}
    </>
  );
}

export function StructurePanel({
  sheet,
  selection,
  onSelect,
  onAddColumn,
  onAddRule,
  onDeleteColumn,
  onDeleteRule,
  onAddGroup,
  onDeleteGroup,
  readOnly = false,
  rulesReadOnly = readOnly,
  onMoveColumn,
}) {
  const [expanded, setExpanded] = React.useState({
    columns: true,
    groups: true,
    rules: true,
  });
  const [ruleViewMode, setRuleViewMode] = React.useState('by-column');
  const [expandedCols, setExpandedCols] = React.useState({});

  function toggle(key) {
    setExpanded((current) => ({ ...current, [key]: !current[key] }));
  }

  if (!sheet) {
    return (
      <div style={{ padding: 20, textAlign: 'center', color: 'var(--text-muted)', fontSize: 13 }}>
        Выберите лист в нижних вкладках.
      </div>
    );
  }

  const ruleGroups = [
    { key: 'formatting', items: sheet.formatting || [], label: 'Стиль', icon: 'palette', color: 'var(--info-500)' },
    { key: 'conditional', items: sheet.conditional || [], label: 'Подсветка', icon: 'bolt', color: 'var(--warning-500)' },
  ];

  const selectedRuleColId = (() => {
    if (selection?.type !== 'rule') return null;
    const rg = ruleGroups.find((g) => g.key === selection.ruleKind);
    const item = rg?.items.find((r) => String(r.id) === String(selection.id));
    return item ? String(item.columnId || item.targetColumnId || '') : null;
  })();

  React.useEffect(() => {
    if (selection?.type === 'column') {
      setExpandedCols((prev) => ({ ...prev, [selection.id]: true }));
    } else if (selection?.type === 'rule') {
      const rg = ruleGroups.find((g) => g.key === selection.ruleKind);
      if (rg) {
        const item = rg.items.find((r) => String(r.id) === String(selection.id));
        if (item) {
          const colId = item.columnId || item.targetColumnId;
          if (colId) setExpandedCols((prev) => ({ ...prev, [colId]: true }));
        }
      }
    }

    function handleKeyDown(e) {
      if (!sheet || readOnly) return;
      if (e.altKey && (e.key === 'ArrowUp' || e.key === 'ArrowDown')) {
        if (selection?.type === 'column') {
          e.preventDefault();
          onMoveColumn?.(selection.id, e.key === 'ArrowUp' ? 'up' : 'down');
        }
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [selection, sheet, readOnly, onMoveColumn]);

  return (
    <div className="structure-tree">
      <TreeSection title="Столбцы" count={sheet.columns.length} onAdd={readOnly ? null : onAddColumn}>
        <TreeBranch
          icon="columns"
          label="Все столбцы"
          open={expanded.columns}
          onToggle={() => toggle('columns')}
          selected={false}
          onSelect={() => {}}
        >
          {[...sheet.columns].sort((a, b) => (a.order ?? a.id) - (b.order ?? b.id)).map((column, index, sortedCols) => {
            const visual = metaDictionary.columnKinds[column.kind];
            const isSelected = (selection?.type === 'column' && String(selection.id) === String(column.id))
              || (selectedRuleColId != null && selectedRuleColId !== '' && selectedRuleColId === String(column.id));

            const isSys = column.kind === 'SYSTEM';
            const canMoveUp = !readOnly && !isSys && index > 1;
            const canMoveDown = !readOnly && !isSys && index < sortedCols.length - 1;

            const actionsSlot = !readOnly && !isSys ? (
              <>
                <IconButton
                  icon="chevronUp"
                  size="xs"
                  tone="ghost"
                  title="Вверх (Alt+↑)"
                  disabled={!canMoveUp}
                  onClick={(e) => { e.stopPropagation(); onMoveColumn?.(column.id, 'up'); }}
                />
                <IconButton
                  icon="chevronDown"
                  size="xs"
                  tone="ghost"
                  title="Вниз (Alt+↓)"
                  disabled={!canMoveDown}
                  onClick={(e) => { e.stopPropagation(); onMoveColumn?.(column.id, 'down'); }}
                />
              </>
            ) : null;

            const colRules = [];
            ruleGroups.forEach(rg => {
              rg.items.forEach(item => {
                if (String(item.columnId) === String(column.id) || String(item.targetColumnId) === String(column.id)) {
                  colRules.push({ ...item, _kind: rg.key, _icon: rg.icon, _color: rg.color });
                }
              });
            });
            const badgeText = colRules.length > 0 ? `${colRules.length} пр.` : null;

            let isDependency = false;
            if (selection?.type === 'rule' && selection.ruleKind === 'formulas') {
              const selRule = (sheet.formulas || []).find(r => String(r.id) === String(selection.id));
              if (selRule?.dependencyColumnIds?.includes(column.id)) {
                isDependency = true;
              }
            }

            const nodeProps = {
              indent: 1,
              icon: visual?.icon || 'columns',
              iconColor: visual?.color,
              label: column.title,
              meta: column.kind !== 'SYSTEM' ? label(column.kind, 'columnKind') : null,
              selected: isSelected,
              onSelect: () => onSelect({ type: 'column', id: column.id }),
              onDelete: readOnly || column.kind === 'SYSTEM' ? null : () => onDeleteColumn(column.id),
              badge: badgeText,
              rightSlot: isDependency ? <span className="tag tone-system" style={{ marginLeft: 6, padding: '1px 4px', fontSize: 9 }}>dep</span> : null,
              actionsSlot,
            };

            return <TreeLeaf key={column.id} {...nodeProps} />;
          })}
        </TreeBranch>
      </TreeSection>

      <TreeSection title="Группировки" count={(sheet.groups || []).length} onAdd={readOnly ? null : onAddGroup}>
        <TreeBranch
          icon="layers"
          label="Группы столбцов"
          open={expanded.groups}
          onToggle={() => toggle('groups')}
          selected={false}
          onSelect={() => {}}
        >
          {(sheet.groups || []).map((group) => {
            const isSelected = selection?.type === 'group' && String(selection.id) === String(group.id);
            return (
              <TreeLeaf
                key={group.id}
                indent={1}
                icon="grid"
                iconColor="var(--brand-500)"
                label={group.title}
                meta={`${group.columnIds.length} стлб.`}
                selected={isSelected}
                onSelect={() => onSelect({ type: 'group', id: group.id })}
                onDelete={readOnly ? null : () => onDeleteGroup(group.id)}
              />
            );
          })}
          {(sheet.groups || []).length === 0 && (
            <div className="small" style={{ padding: '6px 12px 6px 42px' }}>Пока нет группировок</div>
          )}
        </TreeBranch>
      </TreeSection>

      <TreeSection title="Оформление" count={ruleGroups.reduce((sum, g) => sum + g.items.length, 0)} onAdd={rulesReadOnly ? null : onAddRule}>
        <div style={{ padding: '0 10px 10px' }}>
          <div className="segmented" style={{ width: '100%', display: 'flex' }}>
            <button type="button" className={ruleViewMode === 'by-column' ? 'active' : ''} onClick={() => setRuleViewMode('by-column')} style={{ flex: 1 }}>По столбцу</button>
            <button type="button" className={ruleViewMode === 'all' ? 'active' : ''} onClick={() => setRuleViewMode('all')} style={{ flex: 1 }}>Все</button>
          </div>
        </div>

        {ruleViewMode === 'by-column' && (() => {
          const selectedColId = selection?.type === 'column'
            ? String(selection.id)
            : (selectedRuleColId || null);

          if (!selectedColId) {
            return (
              <div className="small" style={{ padding: '8px 16px', color: 'var(--text-muted)' }}>
                Нажмите на столбец, чтобы увидеть его правила.
              </div>
            );
          }

          const colsWithRules = sheet.columns
            .filter((c) => c.kind !== 'SYSTEM')
            .filter((c) => String(c.id) === selectedColId)
            .map((col) => {
              const colRules = [];
              ruleGroups.forEach((rg) => {
                rg.items.forEach((item) => {
                  if (String(item.columnId) === String(col.id) || String(item.targetColumnId) === String(col.id)) {
                    colRules.push({ ...item, _kind: rg.key, _icon: rg.icon, _color: rg.color });
                  }
                });
              });
              return { col, colRules };
            })
            .filter(({ colRules }) => colRules.length > 0);

          if (colsWithRules.length === 0) {
            return (
              <div className="small" style={{ padding: '8px 16px', color: 'var(--text-muted)' }}>
                У выбранного столбца нет правил. Добавьте через кнопку «добавить» выше.
              </div>
            );
          }

          return colsWithRules.map(({ col, colRules }) => {
            const visual = metaDictionary.columnKinds[col.kind];
            const rulesByKind = {};
            ruleGroups.forEach((rg) => {
              rulesByKind[rg.key] = colRules.filter((r) => r._kind === rg.key);
            });
            return (
              <TreeBranch
                key={col.id}
                icon={visual?.icon || 'columns'}
                iconColor={visual?.color}
                label={col.title}
                badge={colRules.length}
                open={expandedCols[col.id] !== false}
                onToggle={() => setExpandedCols((p) => ({ ...p, [col.id]: !p[col.id] }))}
                selected={selectedRuleColId === String(col.id)}
                onSelect={() => onSelect({ type: 'column', id: col.id })}
              >
                {ruleGroups.map((rg) => {
                  const rgRules = rulesByKind[rg.key];
                  const subKey = `col-${col.id}-${rg.key}`;
                  return (
                    <TreeBranch
                      key={rg.key}
                      indent={1}
                      icon={rg.icon}
                      iconColor={rg.color}
                      label={rg.label}
                      badge={rgRules.length || null}
                      open={expanded[subKey] !== false}
                      onToggle={() => toggle(subKey)}
                      selected={false}
                      onSelect={() => {}}
                    >
                      {rgRules.length === 0 && (
                        <div className="small" style={{ padding: '6px 12px 6px 58px' }}>Нет правил</div>
                      )}
                      {rgRules.map((rule) => {
                        const isRuleSel = selection?.type === 'rule' && selection.ruleKind === rule._kind && String(selection.id) === String(rule.id);
                        return (
                          <TreeLeaf
                            key={`${rule._kind}-${rule.id}`}
                            indent={2}
                            icon={rule._icon}
                            iconColor={rule._color}
                            label={rule.title || ruleGroups.find((g) => g.key === rule._kind)?.label || `Правило #${rule.id}`}
                            selected={isRuleSel}
                            onSelect={(e) => { e?.stopPropagation(); onSelect({ type: 'rule', id: rule.id, ruleKind: rule._kind }); }}
                            onDelete={rulesReadOnly ? null : () => onDeleteRule(rule._kind, rule.id)}
                          />
                        );
                      })}
                    </TreeBranch>
                  );
                })}
              </TreeBranch>
            );
          });
        })()}

        {ruleViewMode === 'all' && ruleGroups.map((rg) => (
          <TreeBranch
            key={rg.key}
            icon={rg.icon}
            iconColor={rg.color}
            label={rg.label}
            badge={rg.items.length || null}
            open={expanded[rg.key] !== false}
            onToggle={() => toggle(rg.key)}
            selected={false}
            onSelect={() => {}}
          >
            {rg.items.length === 0 && (
              <div className="small" style={{ padding: '6px 12px 6px 42px' }}>Нет правил</div>
            )}
            {[...rg.items].sort((a,b) => {
              const aIsOrphan = isRuleOrphan(a, rg.key, sheet);
              const bIsOrphan = isRuleOrphan(b, rg.key, sheet);
              if (aIsOrphan && !bIsOrphan) return -1;
              if (!aIsOrphan && bIsOrphan) return 1;
              return 0;
            }).map((item) => {
              const isOrphan = isRuleOrphan(item, rg.key, sheet);
              const column = sheet.columns.find((c) => String(c.id) === String(item.columnId || item.targetColumnId));
              const isSelected = selection?.type === 'rule' && selection.ruleKind === rg.key && String(selection.id) === String(item.id);

              const metaContent = isOrphan
                ? <span className="tag tone-danger" style={{ border: 'none', padding: '0 4px', height: 16 }}>без привязки</span>
                : column ? `→ ${column.title}` : null;

              return (
                <TreeLeaf
                  key={item.id}
                  indent={1}
                  icon={rg.icon}
                  iconColor={isOrphan ? 'var(--danger-500)' : rg.color}
                  label={item.title || column?.title || `Правило #${item.id}`}
                  meta={metaContent}
                  selected={isSelected}
                  onSelect={() => onSelect({ type: 'rule', id: item.id, ruleKind: rg.key })}
                  onDelete={rulesReadOnly ? null : () => onDeleteRule(rg.key, item.id)}
                />
              );
            })}
          </TreeBranch>
        ))}
      </TreeSection>
    </div>
  );
}

