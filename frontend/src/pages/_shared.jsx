import React from 'react';
import { label, options } from '../shared/constants';
import { Field, Button, Modal } from '../shared/ui';
import { Icon } from '../shared/icons';

export function EnumOptions({ values, group, includeEmpty = false, emptyLabel = 'Не выбрано' }) {
  return (
    <>
      {includeEmpty && <option value="">{emptyLabel}</option>}
      {values.map((value) => (
        <option key={value} value={value}>{label(value, group)}</option>
      ))}
    </>
  );
}

export function MultiSelect({ label: fieldLabel, hint, value = [], items, onChange, getLabel = (item) => item.title, emptyHint }) {
  const selected = new Set((value || []).map((v) => String(v)));
  function toggle(id) {
    const next = new Set(selected);
    const strId = String(id);
    if (next.has(strId)) next.delete(strId);
    else next.add(strId);
    onChange(Array.from(next).map((v) => (Number.isNaN(Number(v)) ? v : Number(v))));
  }
  return (
    <Field label={fieldLabel} hint={hint}>
      <div style={{
        display: 'grid', gap: 6, padding: 8,
        border: '1px solid var(--border)',
        borderRadius: 'var(--r-md)',
        background: 'var(--surface)',
        maxHeight: 220,
        overflowY: 'auto',
      }}>
        {items.length === 0 ? (
          <div style={{ color: 'var(--text-muted)', fontSize: 13, padding: 12, textAlign: 'center' }}>
            {emptyHint || 'Нет доступных элементов'}
          </div>
        ) : (
          items.map((item) => {
            const isActive = selected.has(String(item.id));
            return (
              <button
                type="button"
                key={item.id}
                onClick={() => toggle(item.id)}
                style={{
                  display: 'flex', alignItems: 'center', gap: 10,
                  padding: '7px 10px',
                  borderRadius: 6,
                  background: isActive ? 'var(--brand-50)' : 'transparent',
                  color: isActive ? 'var(--brand-700)' : 'var(--text)',
                  fontSize: 13,
                  fontWeight: isActive ? 600 : 500,
                  textAlign: 'left',
                  transition: 'background .12s ease',
                }}
              >
                <span
                  style={{
                    width: 16, height: 16,
                    borderRadius: 4,
                    border: isActive ? '1px solid var(--brand-500)' : '1px solid var(--border-strong)',
                    background: isActive ? 'var(--brand-500)' : '#fff',
                    display: 'grid', placeItems: 'center',
                    flexShrink: 0,
                  }}
                >
                  {isActive && <Icon name="check" size={12} style={{ color: '#fff' }} />}
                </span>
                {getLabel(item)}
              </button>
            );
          })
        )}
      </div>
    </Field>
  );
}

export function FormModal({ title, description, children, onClose, onSubmit, submitText = 'Сохранить', cancelText = 'Отмена', wide = false, xl = false, submitIcon, submitTone = 'primary' }) {
  return (
    <Modal
      title={title}
      description={description}
      onClose={onClose}
      wide={wide}
      xl={xl}
      footer={null}
    >
      <form onSubmit={onSubmit} style={{ display: 'contents' }}>
        <div className="form-grid">{children}</div>
        <div className="modal-footer" style={{ marginTop: 20, marginLeft: -22, marginRight: -22, marginBottom: -20 }}>
          <Button onClick={onClose}>{cancelText}</Button>
          <Button type="submit" tone={submitTone} icon={submitIcon}>{submitText}</Button>
        </div>
      </form>
    </Modal>
  );
}

export function RowActions({ children }) {
  return <div className="row-actions">{children}</div>;
}

export { options };
