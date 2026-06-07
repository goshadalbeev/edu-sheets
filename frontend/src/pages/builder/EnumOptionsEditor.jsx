import React from 'react';
import { CHIP_COLOR_PRESETS } from '../../shared/constants';
import { Button, TextInput } from '../../shared/ui';

export function EnumOptionsEditor({ value = [], onChange, readOnly = false }) {
  const normalized = value.map((o) =>
    typeof o === 'string' ? { value: o, label: o, color: null, textColor: null } : o
  );

  function emit(newList) {
    onChange(newList);
  }

  function addOption() {
    emit([...normalized, { value: '', label: '', color: null, textColor: null }]);
  }

  function removeOption(idx) {
    emit(normalized.filter((_, i) => i !== idx));
  }

  function updateOption(idx, patch) {
    const next = normalized.map((o, i) => (i === idx ? { ...o, ...patch } : o));
    emit(next);
  }

  function setPreset(idx, preset) {
    const p = CHIP_COLOR_PRESETS.find((c) => c.key === preset);
    if (p) {
      updateOption(idx, { color: p.bg, textColor: p.fg });
    } else {
      updateOption(idx, { color: null, textColor: null });
    }
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
      <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '.06em' }}>
        Варианты выбора
      </div>

      {normalized.length === 0 && (
        <div style={{ fontSize: 12, color: 'var(--danger-500, #c22929)', padding: '4px 0' }}>
          Добавьте хотя бы один вариант
        </div>
      )}

      {normalized.map((opt, idx) => (
        <div key={idx} style={{ display: 'flex', flexDirection: 'column', gap: 6, padding: '8px 10px', border: '1px solid var(--border)', borderRadius: 8, background: 'var(--surface)' }}>
          <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
            <div style={{ flex: 1 }}>
              <TextInput
                label="Значение"
                value={opt.value}
                disabled={readOnly}
                onChange={(e) => updateOption(idx, { value: e.target.value, label: opt.label || e.target.value })}
              />
            </div>
            <div style={{ flex: 1 }}>
              <TextInput
                label="Метка"
                value={opt.label || opt.value}
                disabled={readOnly}
                onChange={(e) => updateOption(idx, { label: e.target.value })}
              />
            </div>
            {!readOnly && (
              <button
                type="button"
                style={{ marginTop: 18, background: 'none', border: 'none', cursor: 'pointer', color: 'var(--danger-500)', padding: '2px 6px', borderRadius: 4 }}
                onClick={() => removeOption(idx)}
                title="Удалить вариант"
              >
                ✕
              </button>
            )}
          </div>

          <div style={{ display: 'flex', gap: 5, alignItems: 'center' }}>
            <span style={{ fontSize: 11, color: 'var(--text-muted)', marginRight: 4 }}>Цвет:</span>
            <button
              type="button"
              onClick={() => setPreset(idx, null)}
              disabled={readOnly}
              title="Без цвета"
              style={{
                width: 22, height: 22, borderRadius: 4, border: '2px solid',
                borderColor: !opt.color ? 'var(--brand-600)' : 'var(--border)',
                background: 'white', cursor: 'pointer', fontSize: 10
              }}
            >✕</button>
            {CHIP_COLOR_PRESETS.map((preset) => (
              <button
                key={preset.key}
                type="button"
                onClick={() => setPreset(idx, preset.key)}
                disabled={readOnly}
                title={preset.label}
                style={{
                  width: 22, height: 22, borderRadius: 4, border: '2px solid',
                  borderColor: opt.color === preset.bg ? preset.fg : 'transparent',
                  background: preset.bg, cursor: 'pointer'
                }}
              />
            ))}

            {opt.value && (
              <span style={{
                marginLeft: 8,
                display: 'inline-block',
                padding: '2px 8px',
                borderRadius: 12,
                fontSize: 12,
                fontWeight: 500,
                background: opt.color || 'var(--surface-2)',
                color: opt.textColor || 'var(--text)',
                border: '1px solid',
                borderColor: opt.color ? opt.textColor || 'transparent' : 'var(--border)',
              }}>
                {opt.label || opt.value}
              </span>
            )}
          </div>
        </div>
      ))}

      {!readOnly && (
        <button
          type="button"
          onClick={addOption}
          style={{
            display: 'flex', alignItems: 'center', gap: 6,
            padding: '6px 12px', border: '1px dashed var(--border)',
            borderRadius: 8, background: 'none', cursor: 'pointer',
            fontSize: 13, color: 'var(--brand-600)'
          }}
        >
          + Добавить вариант
        </button>
      )}
    </div>
  );
}
