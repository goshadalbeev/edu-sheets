import React from 'react';
import { Link } from 'react-router-dom';
import { statusTone } from './constants';
import { Icon } from './icons';

export function PageHeader({ title, description, eyebrow, eyebrowIcon, actions }) {
  return (
    <div className="page-header">
      <div className="page-header-text">
        {eyebrow && (
          <div className="eyebrow">
            {eyebrowIcon && <Icon name={eyebrowIcon} size={14} />}
            <span>{eyebrow}</span>
          </div>
        )}
        <h1>{title}</h1>
        {description && <p>{description}</p>}
      </div>
      {actions && <div className="page-actions">{actions}</div>}
    </div>
  );
}

export function Button({
  children, icon, iconAfter,
  tone = 'secondary', size = 'md',
  className = '', type = 'button',
  ...props
}) {
  const classes = ['btn', `btn-${tone}`, size !== 'md' ? `btn-${size}` : '', className]
    .filter(Boolean)
    .join(' ');
  return (
    <button type={type} className={classes} {...props}>
      {icon && <span className="btn-icon"><Icon name={icon} size={size === 'xs' ? 13 : size === 'sm' ? 14 : 16} /></span>}
      {children && <span>{children}</span>}
      {iconAfter && <span className="btn-icon"><Icon name={iconAfter} size={size === 'xs' ? 13 : size === 'sm' ? 14 : 16} /></span>}
    </button>
  );
}

export function ButtonLink({
  children, icon, iconAfter,
  tone = 'secondary', size = 'md',
  className = '', ...props
}) {
  const classes = ['btn', `btn-${tone}`, size !== 'md' ? `btn-${size}` : '', className]
    .filter(Boolean)
    .join(' ');
  return (
    <Link className={classes} {...props}>
      {icon && <span className="btn-icon"><Icon name={icon} size={size === 'xs' ? 13 : size === 'sm' ? 14 : 16} /></span>}
      {children && <span>{children}</span>}
      {iconAfter && <span className="btn-icon"><Icon name={iconAfter} size={size === 'xs' ? 13 : size === 'sm' ? 14 : 16} /></span>}
    </Link>
  );
}

export function IconButton({ icon, tone = 'ghost', size = 'sm', title, ...props }) {
  return (
    <Button tone={tone} size={size} className="btn-icon-only" title={title} aria-label={title} {...props}>
      <Icon name={icon} size={size === 'xs' ? 13 : 15} />
    </Button>
  );
}

export function ButtonGroup({ children, className = '' }) {
  return <div className={`btn-group ${className}`}>{children}</div>;
}

export function Card({ children, className = '', accent, hoverable = false, onClick, style }) {
  const cls = ['card', className, accent && `accent-${accent}`, hoverable && 'hoverable', onClick && 'clickable']
    .filter(Boolean)
    .join(' ');
  return <section className={cls} style={style} onClick={onClick}>{children}</section>;
}

export function CardHeader({ title, description, icon, actions, eyebrow }) {
  return (
    <div className="card-header">
      <div className="card-title">
        {eyebrow && <div className="small" style={{ fontWeight: 700, letterSpacing: '.06em', textTransform: 'uppercase' }}>{eyebrow}</div>}
        <h2 style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          {icon && <Icon name={icon} size={18} />}
          {title}
        </h2>
        {description && <p>{description}</p>}
      </div>
      {actions && <div className="card-actions">{actions}</div>}
    </div>
  );
}

export function CardBody({ children, className = '' }) {
  return <div className={`card-body ${className}`}>{children}</div>;
}

export function CardFooter({ children, className = '' }) {
  return <div className={`card-footer ${className}`}>{children}</div>;
}

export function StatCard({ label, value, hint, icon, tone = 'brand', to, onClick }) {
  const Wrap = to ? Link : 'div';
  const props = to ? { to } : onClick ? { onClick, role: 'button', tabIndex: 0 } : {};
  return (
    <Wrap className={`stat-card tone-${tone}`} {...props}>
      <div className="stat-icon">{icon && <Icon name={icon} size={22} />}</div>
      <div>
        <div className="stat-label">{label}</div>
        <div className="stat-value">{value}</div>
        {hint && <div className="stat-hint">{hint}</div>}
      </div>
      {to && <Icon name="chevronRight" size={18} style={{ color: 'var(--text-soft)' }} />}
    </Wrap>
  );
}

export function Badge({ value, children, tone, icon, dot = false }) {
  const resolvedTone = tone || statusTone(value);
  return (
    <span className={`badge badge-${resolvedTone}`}>
      {dot && <span className="dot" />}
      {icon && <Icon name={icon} size={12} />}
      {children || value || '—'}
    </span>
  );
}

export function Tag({ children, icon, tone = 'default' }) {
  const cls = tone === 'default' ? 'tag' : `tag tone-${tone}`;
  return (
    <span className={cls}>
      {icon && <Icon name={icon} size={12} />}
      {children}
    </span>
  );
}

export function Chip({ children, active = false, icon, onClick, as: As = 'button', ...rest }) {
  const cls = ['chip', active && 'active'].filter(Boolean).join(' ');
  return (
    <As type={As === 'button' ? 'button' : undefined} className={cls} onClick={onClick} {...rest}>
      {icon && <span className="chip-icon"><Icon name={icon} size={14} /></span>}
      {children}
    </As>
  );
}

export function Field({ label, error, hint, required, children, className = '' }) {
  return (
    <div className={`field ${className}`}>
      {label && (
        <label className="field-label">
          {label}
          {required && <span className="required">*</span>}
        </label>
      )}
      {children}
      {hint && <small className="field-hint">{hint}</small>}
      {error && <small className="field-error">{error}</small>}
    </div>
  );
}

export function TextInput({ label, error, hint, required, className, ...props }) {
  return (
    <Field label={label} error={error} hint={hint} required={required} className={className}>
      <input {...props} />
    </Field>
  );
}

export function TextArea({ label, error, hint, required, className, rows = 4, ...props }) {
  return (
    <Field label={label} error={error} hint={hint} required={required} className={className}>
      <textarea rows={rows} {...props} />
    </Field>
  );
}

function CustomSelect({ value, onChange, disabled, children, ...rest }) {
  const [open, setOpen] = React.useState(false);
  const [items, setItems] = React.useState([]);
  const containerRef = React.useRef(null);
  const hiddenSelectRef = React.useRef(null);
  const itemsSigRef = React.useRef('');

  React.useEffect(() => {
    if (!hiddenSelectRef.current) return;
    const opts = Array.from(hiddenSelectRef.current.options).map((o) => ({
      value: o.value,
      label: o.text,
      disabled: o.disabled,
    }));
    const sig = opts.map((o) => `${o.value}|${o.label}|${o.disabled}`).join(',');
    if (sig !== itemsSigRef.current) {
      itemsSigRef.current = sig;
      setItems(opts);
    }
  });

  React.useEffect(() => {
    if (!open) return;
    function handleMouseDown(e) {
      if (containerRef.current && !containerRef.current.contains(e.target)) {
        setOpen(false);
      }
    }
    document.addEventListener('mousedown', handleMouseDown);
    return () => document.removeEventListener('mousedown', handleMouseDown);
  }, [open]);

  const strValue = String(value ?? '');
  const selected = items.find((i) => i.value === strValue);
  const displayLabel = (selected?.label ?? String(value ?? '')) || '—';

  function handleSelect(itemValue) {
    setOpen(false);
    if (onChange) onChange({ target: { value: itemValue } });
  }

  return (
    <div className="custom-select" ref={containerRef}>
      <select
        ref={hiddenSelectRef}
        value={strValue}
        onChange={() => {}}
        tabIndex={-1}
        aria-hidden="true"
        style={{ display: 'none' }}
      >
        {children}
      </select>
      <button
        type="button"
        className="custom-select-btn"
        onClick={() => !disabled && setOpen((o) => !o)}
        disabled={disabled}
        aria-haspopup="listbox"
        aria-expanded={open}
      >
        <span>{displayLabel}</span>
        <Icon name="chevronDown" size={14} />
      </button>
      {open && (
        <div className="custom-select-menu" role="listbox">
          {items.map((item) => (
            <div
              key={item.value}
              role="option"
              aria-selected={item.value === strValue}
              className={[
                'custom-select-item',
                item.value === strValue ? 'active' : '',
                item.disabled ? 'disabled' : '',
              ].join(' ').trim()}
              onMouseDown={() => !item.disabled && handleSelect(item.value)}
            >
              {item.label}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

export function SelectInput({ label, error, hint, required, className, children, ...props }) {
  return (
    <Field label={label} error={error} hint={hint} required={required} className={className}>
      <CustomSelect {...props}>{children}</CustomSelect>
    </Field>
  );
}

export function Checkbox({ label, checked, onChange, hint, disabled }) {
  return (
    <label className="checkbox-field">
      <input
        type="checkbox"
        checked={!!checked}
        disabled={disabled}
        onChange={(event) => onChange(event.target.checked)}
      />
      <span>
        {label}
        {hint && <small>{hint}</small>}
      </span>
    </label>
  );
}

export function SearchBox({ value, onChange, placeholder = 'Поиск', className = '' }) {
  return (
    <input
      className={`search-box ${className}`}
      type="search"
      value={value}
      onChange={(event) => onChange(event.target.value)}
      placeholder={placeholder}
    />
  );
}

export function SegmentedControl({ value, onChange, options, className = '' }) {
  return (
    <div className={`segmented ${className}`}>
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          className={value === option.value ? 'active' : ''}
          onClick={() => onChange(option.value)}
        >
          {option.icon && <Icon name={option.icon} size={14} style={{ marginRight: 6, verticalAlign: -2 }} />}
          {option.label}
        </button>
      ))}
    </div>
  );
}

export function Tabs({ value, onChange, options, tabs, className = '', variant = 'line' }) {
  const items = options || tabs || [];
  return (
    <div className={`tabs ${variant === 'pill' ? 'pill-tabs' : ''} ${className}`}>
      {items.map((option) => (
        <button
          key={option.value}
          type="button"
          className={value === option.value ? 'active' : ''}
          onClick={() => onChange(option.value)}
        >
          {option.icon && <Icon name={option.icon} size={14} style={{ marginRight: 6, verticalAlign: -2 }} />}
          {option.label}
          {option.count !== undefined && (
            <span style={{ marginLeft: 6, fontSize: 11, color: 'var(--text-muted)', fontFamily: 'var(--font-mono)' }}>
              {option.count}
            </span>
          )}
        </button>
      ))}
    </div>
  );
}

export function Alert({ tone = 'info', icon, title, children, className = '' }) {
  const defaultIcon = icon || (tone === 'danger' ? 'xCircle' : tone === 'warning' ? 'warning' : tone === 'success' ? 'checkCircle' : 'info');
  return (
    <div className={['alert', `alert-${tone}`, className].filter(Boolean).join(' ')}>
      <span className="alert-icon"><Icon name={defaultIcon} size={18} /></span>
      <div className="alert-body">
        {title && <strong>{title}</strong>}
        {children && <div>{children}</div>}
      </div>
    </div>
  );
}

export function ErrorPanel({ error, title = 'Не удалось выполнить действие' }) {
  if (!error) return null;
  return (
    <Alert tone="danger" title={title}>
      <p>{error.message}</p>
      {error.violations?.length > 0 && (
        <ul style={{ margin: '8px 0 0 20px', padding: 0 }}>
          {error.violations.map((item) => <li key={item}>{item}</li>)}
        </ul>
      )}
    </Alert>
  );
}

export function LoadingState({ title = 'Загрузка', description = 'Собираем данные…' }) {
  return (
    <div className="state">
      <div className="spinner" />
      <h2>{title}</h2>
      <p>{description}</p>
    </div>
  );
}

export function EmptyState({ icon = 'sparkles', title, description, action }) {
  return (
    <div className="state">
      <div className="state-icon"><Icon name={icon} size={26} /></div>
      <h2>{title}</h2>
      {description && <p>{description}</p>}
      {action && <div>{action}</div>}
    </div>
  );
}

export function Modal({ title, description, children, onClose, wide = false, xl = false, footer }) {
  const cls = ['modal', wide && 'modal-wide', xl && 'modal-xl'].filter(Boolean).join(' ');
  React.useEffect(() => {
    const onKey = (event) => event.key === 'Escape' && onClose?.();
    window.addEventListener('keydown', onKey);
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      window.removeEventListener('keydown', onKey);
      document.body.style.overflow = prev;
    };
  }, [onClose]);

  return (
    <div className="modal-backdrop" role="presentation" onMouseDown={onClose}>
      <div className={cls} role="dialog" aria-modal="true" onMouseDown={(event) => event.stopPropagation()}>
        <div className="modal-header">
          <div className="modal-title">
            <h2>{title}</h2>
            {description && <p>{description}</p>}
          </div>
          <IconButton icon="close" onClick={onClose} title="Закрыть" />
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-footer">{footer}</div>}
      </div>
    </div>
  );
}

export function ConfirmDialog({ title, description, confirmText = 'Подтвердить', tone = 'danger', onConfirm, onCancel }) {
  return (
    <Modal
      title={title}
      onClose={onCancel}
      footer={
        <>
          <Button onClick={onCancel}>Отмена</Button>
          <Button tone={tone} onClick={onConfirm}>{confirmText}</Button>
        </>
      }
    >
      <p>{description}</p>
    </Modal>
  );
}

export function Drawer({ title, description, children, onClose, footer, wide = false }) {
  React.useEffect(() => {
    const onKey = (event) => event.key === 'Escape' && onClose?.();
    window.addEventListener('keydown', onKey);
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      window.removeEventListener('keydown', onKey);
      document.body.style.overflow = prev;
    };
  }, [onClose]);

  return (
    <>
      <div className="drawer-backdrop" onMouseDown={onClose} />
      <aside className={`drawer ${wide ? 'drawer-wide' : ''}`} role="dialog" aria-modal="true">
        <div className="drawer-header">
          <div>
            <h2>{title}</h2>
            {description && <p>{description}</p>}
          </div>
          <IconButton icon="close" onClick={onClose} title="Закрыть" />
        </div>
        <div className="drawer-body">{children}</div>
        {footer && <div className="drawer-footer">{footer}</div>}
      </aside>
    </>
  );
}

export function ToastStack({ toasts, onDismiss }) {
  return (
    <div className="toast-stack">
      {toasts.map((toast) => (
        <div className={`toast toast-${toast.tone}`} key={toast.id}>
          <button type="button" onClick={() => onDismiss(toast.id)} aria-label="Скрыть"><Icon name="close" size={14} /></button>
          <strong>{toast.title}</strong>
          {toast.message && <p>{toast.message}</p>}
        </div>
      ))}
    </div>
  );
}

export function Stepper({ steps, currentIndex }) {
  return (
    <div className="stepper">
      {steps.map((step, index) => {
        const isDone = index < currentIndex;
        const isActive = index === currentIndex;
        return (
          <div key={step.label} className={`step ${isDone ? 'done' : ''} ${isActive ? 'active' : ''}`}>
            <div className="step-dot">
              {isDone ? <Icon name="check" size={14} /> : index + 1}
            </div>
            <div className="step-text">
              <strong>{step.label}</strong>
              {step.hint && <span>{step.hint}</span>}
            </div>
          </div>
        );
      })}
    </div>
  );
}

export function Checklist({ items }) {
  return (
    <div className="checklist">
      {items.map((item, index) => {
        const body = (
          <>
            <div className="ck-mark">{item.done ? <Icon name="check" size={12} /> : index + 1}</div>
            <div>
              <div style={{ fontWeight: 500 }}>{item.label}</div>
              {item.hint && <div className="small">{item.hint}</div>}
            </div>
            {item.to && <Icon name="chevronRight" size={16} className="ck-chev" />}
          </>
        );
        const className = item.done ? 'done' : '';
        return item.to ? (
          <Link key={item.label} to={item.to} className={className}>{body}</Link>
        ) : (
          <div key={item.label} className={className}>{body}</div>
        );
      })}
    </div>
  );
}

export function Timeline({ items }) {
  return (
    <div className="timeline">
      {items.map((item, index) => (
        <div key={index} className={`timeline-item ${item.tone || ''}`}>
          {item.time && <div className="ti-time">{item.time}</div>}
          <div className="ti-title">{item.title}</div>
          {item.body && <div className="ti-body">{item.body}</div>}
          {item.actions && <div className="ti-actions">{item.actions}</div>}
        </div>
      ))}
    </div>
  );
}

export function ProgressBar({ value, max = 100 }) {
  const pct = Math.max(0, Math.min(100, (Number(value) / Number(max)) * 100));
  return (
    <div className="progress">
      <div className="progress-fill" style={{ width: `${pct}%` }} />
    </div>
  );
}

export function KeyValueList({ items, compact = false }) {
  return (
    <dl className={`kv-list ${compact ? 'compact' : ''}`} style={{ margin: 0 }}>
      {items.map((item, index) => (
        <div className="kv-row" key={index}>
          <dt className="kv-key">{item.label}</dt>
          <dd className="kv-value" style={{ margin: 0 }}>{item.value || <span className="muted">—</span>}</dd>
        </div>
      ))}
    </dl>
  );
}

export function Table({ headers, children, empty = 'Пока нет данных', emptyIcon = 'sparkles' }) {
  const count = React.Children.count(children);
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            {headers.map((header, idx) => (
              <th key={idx} style={header?.align ? { textAlign: header.align } : undefined}>
                {typeof header === 'string' ? header : header.label}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {count ? children : (
            <tr>
              <td colSpan={headers.length}>
                <EmptyState icon={emptyIcon} title={empty} />
              </td>
            </tr>
          )}
        </tbody>
      </table>
    </div>
  );
}

export function JsonBlock({ value }) {
  const json = typeof value === 'string' ? value : JSON.stringify(value, null, 2);
  return <pre className="mono" style={{ margin: 0, padding: 16, background: '#0f172a', color: '#dbeafe', borderRadius: 8, fontSize: 12, maxHeight: 520, overflow: 'auto' }}>{json}</pre>;
}

export function Avatar({ name = '', size = 36 }) {
  const initials = String(name).split(' ').filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase() || '?';
  return (
    <div
      className="user-avatar"
      style={{
        width: size, height: size, borderRadius: 999,
        display: 'grid', placeItems: 'center',
        background: 'linear-gradient(135deg, var(--brand-500), #9e6bff)',
        color: '#fff', fontWeight: 700,
        fontSize: size <= 24 ? 10 : size <= 36 ? 13 : 16,
      }}
    >
      {initials}
    </div>
  );
}

export function Pagination({
  page,
  totalPages,
  size,
  totalElements,
  onPageChange,
  onSizeChange,
  sizeOptions = [25, 50, 100],
}) {
  if (totalPages <= 1 && !onSizeChange) return null;

  const from = totalElements === 0 ? 0 : page * size + 1;
  const to = Math.min((page + 1) * size, totalElements);

  const pages = React.useMemo(() => {
    const result = [];
    const delta = 2;
    const left = Math.max(0, page - delta);
    const right = Math.min(totalPages - 1, page + delta);
    if (left > 0) { result.push(0); if (left > 1) result.push(-1); }
    for (let i = left; i <= right; i++) result.push(i);
    if (right < totalPages - 1) {
      if (right < totalPages - 2) result.push(-1);
      result.push(totalPages - 1);
    }
    return result;
  }, [page, totalPages]);

  return (
    <div style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '10px 18px', flexWrap: 'wrap' }}>
      <span className="small" style={{ color: 'var(--text-muted)', marginRight: 'auto' }}>
        {totalElements === 0 ? 'Нет записей' : `${from}–${to} из ${totalElements}`}
      </span>

      {onSizeChange && (
        <select
          value={size}
          onChange={(e) => onSizeChange(Number(e.target.value))}
          style={{ fontSize: 13, padding: '4px 6px', borderRadius: 6, border: '1px solid var(--border)' }}
        >
          {sizeOptions.map((s) => <option key={s} value={s}>{s} / стр.</option>)}
        </select>
      )}

      <div style={{ display: 'flex', gap: 4 }}>
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={page === 0}
          onClick={() => onPageChange(0)}
          title="Первая"
        >
          <Icon name="chevronsLeft" size={14} />
        </button>
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={page === 0}
          onClick={() => onPageChange(page - 1)}
          title="Назад"
        >
          <Icon name="chevronLeft" size={14} />
        </button>

        {pages.map((p, i) =>
          p === -1
            ? <span key={`ellipsis-${i}`} style={{ padding: '4px 8px', fontSize: 13, color: 'var(--text-muted)' }}>…</span>
            : (
              <button
                key={p}
                type="button"
                className={`btn btn-sm ${p === page ? 'btn-primary' : 'btn-secondary'}`}
                onClick={() => onPageChange(p)}
                style={{ minWidth: 32 }}
              >
                {p + 1}
              </button>
            ),
        )}

        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={page >= totalPages - 1}
          onClick={() => onPageChange(page + 1)}
          title="Вперёд"
        >
          <Icon name="chevronRight" size={14} />
        </button>
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={page >= totalPages - 1}
          onClick={() => onPageChange(totalPages - 1)}
          title="Последняя"
        >
          <Icon name="chevronsRight" size={14} />
        </button>
      </div>
    </div>
  );
}

export function ConfirmModal({
  title = 'Подтверждение',
  description,
  confirmText = 'Подтвердить',
  cancelText = 'Отмена',
  tone = 'danger',
  onConfirm,
  onClose,
  busy = false,
}) {
  return (
    <Modal title={title} description={description} onClose={onClose}>
      <div className="modal-footer" style={{ marginTop: 24, marginLeft: -22, marginRight: -22, marginBottom: -20 }}>
        <Button onClick={onClose} disabled={busy}>{cancelText}</Button>
        <Button tone={tone} onClick={onConfirm} disabled={busy}>
          {busy ? 'Выполняется…' : confirmText}
        </Button>
      </div>
    </Modal>
  );
}

export function AsyncCombobox({
  label: fieldLabel,
  placeholder = 'Поиск…',
  value,
  onChange,
  loadOptions,
  emptyText = 'Нет результатов',
}) {
  const [query, setQuery] = React.useState('');
  const [options, setOptions] = React.useState([]);
  const [loading, setLoading] = React.useState(false);
  const [open, setOpen] = React.useState(false);
  const [selected, setSelected] = React.useState(null);
  const timerRef = React.useRef(null);
  const ref = React.useRef(null);

  React.useEffect(() => {
    function handleClick(e) { if (ref.current && !ref.current.contains(e.target)) setOpen(false); }
    document.addEventListener('mousedown', handleClick);
    return () => document.removeEventListener('mousedown', handleClick);
  }, []);

  React.useEffect(() => {
    if (!open) return;
    clearTimeout(timerRef.current);
    timerRef.current = setTimeout(async () => {
      setLoading(true);
      try {
        const results = await loadOptions(query);
        setOptions(results || []);
      } catch {
        setOptions([]);
      } finally {
        setLoading(false);
      }
    }, 250);
    return () => clearTimeout(timerRef.current);
  }, [query, open, loadOptions]);

  function select(opt) {
    setSelected(opt);
    onChange(opt?.id ?? null);
    setOpen(false);
    setQuery('');
  }

  const displayLabel = value == null ? '' : (selected?.label ?? String(value));

  return (
    <Field label={fieldLabel}>
      <div ref={ref} style={{ position: 'relative' }}>
        <input
          type="text"
          className="input"
          placeholder={value != null ? displayLabel : placeholder}
          value={query}
          onFocus={() => setOpen(true)}
          onChange={(e) => { setQuery(e.target.value); setOpen(true); }}
          style={{ width: '100%' }}
        />
        {value != null && !query && (
          <button
            type="button"
            onClick={() => select(null)}
            style={{
              position: 'absolute', right: 8, top: '50%', transform: 'translateY(-50%)',
              background: 'none', border: 'none', cursor: 'pointer',
              color: 'var(--text-muted)', lineHeight: 1,
            }}
          >
            <Icon name="x" size={14} />
          </button>
        )}
        {open && (
          <div style={{
            position: 'absolute', top: '100%', left: 0, right: 0, zIndex: 1000,
            background: 'var(--surface)', border: '1px solid var(--border)',
            borderRadius: 'var(--r-md)', boxShadow: 'var(--shadow-md)',
            maxHeight: 240, overflowY: 'auto', marginTop: 4,
          }}>
            {loading && <div style={{ padding: '10px 14px', fontSize: 13, color: 'var(--text-muted)' }}>Поиск…</div>}
            {!loading && options.length === 0 && (
              <div style={{ padding: '10px 14px', fontSize: 13, color: 'var(--text-muted)' }}>{emptyText}</div>
            )}
            {options.map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => select(opt)}
                style={{
                  display: 'block', width: '100%', textAlign: 'left',
                  padding: '8px 14px', fontSize: 13,
                  background: opt.id === value ? 'var(--brand-50)' : 'transparent',
                  color: opt.id === value ? 'var(--brand-700)' : 'var(--text)',
                  border: 'none', cursor: 'pointer',
                }}
              >
                {opt.label}
              </button>
            ))}
          </div>
        )}
      </div>
    </Field>
  );
}

export function BulkActionBar({ count, actions, onClear }) {
  if (count === 0) return null;
  return (
    <div
      style={{
        position: 'fixed', bottom: 24, left: '50%', transform: 'translateX(-50%)',
        zIndex: 200,
        background: 'var(--gray-900, #1e293b)', color: '#fff',
        padding: '10px 16px',
        borderRadius: 12,
        boxShadow: '0 8px 32px rgba(0,0,0,.35)',
        display: 'flex', alignItems: 'center', gap: 10,
        minWidth: 320,
      }}
    >
      <span style={{ fontSize: 13, fontWeight: 600, marginRight: 4 }}>
        Выбрано: {count}
      </span>
      <div style={{ flex: 1, display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        {actions}
      </div>
      <button
        type="button"
        onClick={onClear}
        style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#94a3b8', lineHeight: 1 }}
        title="Снять выделение"
      >
        <Icon name="x" size={16} />
      </button>
    </div>
  );
}

export function BulkButton({ children, icon, onClick, tone = 'ghost-white', disabled }) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      style={{
        display: 'inline-flex', alignItems: 'center', gap: 6,
        padding: '5px 10px', borderRadius: 8, fontSize: 13, fontWeight: 500,
        cursor: disabled ? 'default' : 'pointer',
        opacity: disabled ? .5 : 1,
        background: tone === 'danger' ? '#dc26261a' : 'rgba(255,255,255,.1)',
        color: tone === 'danger' ? '#f87171' : '#f1f5f9',
        border: '1px solid',
        borderColor: tone === 'danger' ? '#dc26264d' : 'rgba(255,255,255,.15)',
        transition: 'background .12s',
      }}
    >
      {icon && <Icon name={icon} size={14} />}
      {children}
    </button>
  );
}

export function TransferList({ currentIds = [], loadOptions, onSave, onClose, busy = false, title = 'Управление составом' }) {
  const [query, setQuery] = React.useState('');
  const [options, setOptions] = React.useState([]);
  const [searchLoading, setSearchLoading] = React.useState(false);
  const [selected, setSelected] = React.useState(() => new Set(currentIds.map(String)));
  const timerRef = React.useRef(null);

  React.useEffect(() => {
    clearTimeout(timerRef.current);
    timerRef.current = setTimeout(async () => {
      setSearchLoading(true);
      try {
        const results = await loadOptions(query);
        setOptions(results || []);
      } catch {
        setOptions([]);
      } finally {
        setSearchLoading(false);
      }
    }, 250);
    return () => clearTimeout(timerRef.current);
  }, [query, loadOptions]);

  function toggle(id) {
    setSelected((prev) => {
      const next = new Set(prev);
      const key = String(id);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  }

  async function handleSave() {
    const prev = new Set(currentIds.map(String));
    const add = [...selected].filter((id) => !prev.has(id)).map(Number);
    const remove = [...prev].filter((id) => !selected.has(id)).map(Number);
    await onSave(add, remove);
  }

  return (
    <Modal title={title} onClose={onClose} wide>
      <div style={{ marginBottom: 12 }}>
        <input
          type="text"
          className="input"
          placeholder="Поиск студента по ФИО…"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          style={{ width: '100%' }}
          autoFocus
        />
      </div>
      <div style={{
        border: '1px solid var(--border)', borderRadius: 'var(--r-md)',
        maxHeight: 360, overflowY: 'auto',
      }}>
        {searchLoading && <div style={{ padding: '12px 16px', fontSize: 13, color: 'var(--text-muted)' }}>Поиск…</div>}
        {!searchLoading && options.length === 0 && (
          <div style={{ padding: '12px 16px', fontSize: 13, color: 'var(--text-muted)', textAlign: 'center' }}>
            {query ? 'Ничего не найдено' : 'Начните вводить имя'}
          </div>
        )}
        {options.map((opt) => {
          const isSelected = selected.has(String(opt.id));
          return (
            <button
              key={opt.id}
              type="button"
              onClick={() => toggle(opt.id)}
              style={{
                display: 'flex', alignItems: 'center', gap: 10,
                width: '100%', textAlign: 'left', padding: '8px 14px',
                fontSize: 13, border: 'none', cursor: 'pointer',
                background: isSelected ? 'var(--brand-50)' : 'transparent',
                color: isSelected ? 'var(--brand-700)' : 'var(--text)',
              }}
            >
              <span style={{
                width: 16, height: 16, borderRadius: 4, flexShrink: 0,
                border: isSelected ? '1px solid var(--brand-500)' : '1px solid var(--border-strong)',
                background: isSelected ? 'var(--brand-500)' : '#fff',
                display: 'grid', placeItems: 'center',
              }}>
                {isSelected && <Icon name="check" size={10} style={{ color: '#fff' }} />}
              </span>
              {opt.label}
            </button>
          );
        })}
      </div>
      <p className="small" style={{ color: 'var(--text-muted)', marginTop: 8 }}>
        Выбрано: {selected.size} студентов
      </p>
      <div className="modal-footer" style={{ marginTop: 20, marginLeft: -22, marginRight: -22, marginBottom: -20 }}>
        <Button onClick={onClose} disabled={busy}>Отмена</Button>
        <Button tone="primary" onClick={handleSave} disabled={busy}>
          {busy ? 'Сохраняем…' : 'Сохранить состав'}
        </Button>
      </div>
    </Modal>
  );
}

