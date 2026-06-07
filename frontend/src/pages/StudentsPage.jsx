import React from 'react';
import { useAuth } from '../app/AuthProvider';
import { useStudents, useForm } from '../shared/store';
import { useUrlState } from '../shared/useUrlState';
import {
  Badge, BulkActionBar, BulkButton, Button, Card, Checkbox,
  ConfirmModal, ErrorPanel, IconButton, LoadingState,
  PageHeader, Pagination, SearchBox, SegmentedControl,
  StatCard, Table, TextInput,
} from '../shared/ui';
import { FormModal, RowActions } from './_shared';

const URL_DEFAULTS = {
  q: '',
  active: '',
  groupId: '',
  page: 0,
  size: 50,
  sort: 'fullName',
  sortDir: 'asc',
};

export function StudentsPage() {
  const { api } = useAuth();

  const [urlState, setUrlState] = useUrlState(URL_DEFAULTS);

  const params = React.useMemo(() => ({
    q: urlState.q || undefined,
    active: urlState.active === 'true' ? true : urlState.active === 'false' ? false : undefined,
    groupId: urlState.groupId ? Number(urlState.groupId) : undefined,
    page: Number(urlState.page) || 0,
    size: Number(urlState.size) || 50,
    sort: urlState.sort || 'fullName',
    sortDir: urlState.sortDir || 'asc',
  }), [urlState]);

  const [localQ, setLocalQ] = React.useState(urlState.q || '');
  const debounceRef = React.useRef(null);

  function handleQChange(q) {
    setLocalQ(q);
    clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      setUrlState((s) => ({ ...s, q, page: 0 }));
    }, 300);
  }

  const { data: page, loading, error, refetch } = useStudents(params);

  const [editing, setEditing] = React.useState(null);
  const [confirm, setConfirm] = React.useState(null);
  const [selected, setSelected] = React.useState(new Set());
  const [busy, setBusy] = React.useState(false);
  const [mutationError, setMutationError] = React.useState(null);

  const importFileRef = React.useRef(null);
  const [importState, setImportState] = React.useState(null);

  async function handleImportFile(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    e.target.value = '';
    setImportState({ uploading: true });
    try {
      const result = await api.core.students.importExcel(file);
      setImportState({ result });
      await refetch();
    } catch (err) {
      setImportState({ error: err });
    }
  }

  React.useEffect(() => { setSelected(new Set()); }, [params]);

  const rows = page?.content ?? [];
  const allOnPageSelected = rows.length > 0 && rows.every((r) => selected.has(r.id));

  function toggleSelectAll() {
    if (allOnPageSelected) {
      setSelected(new Set());
    } else {
      setSelected(new Set(rows.map((r) => r.id)));
    }
  }

  function toggleSelect(id) {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id); else next.add(id);
      return next;
    });
  }

  async function handleSave(student) {
    setBusy(true);
    setMutationError(null);
    try {
      if (student.id) {
        await api.core.students.update(student.id, {
          fullName: student.name,
          email: student.email || null,
          setEmail: true,
          subgroup: student.subgroup || null,
          setSubgroup: true,
          active: student.status,
        });
      } else {
        await api.core.students.create({
          fullName: student.name,
          email: student.email || null,
          subgroup: student.subgroup || null,
          studentBookNumber: null,
        });
      }
      setEditing(null);
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
    }
  }

  async function remove(id) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.students.remove(id);
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  async function toggleStatus(student) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.students.setStatus(student.id, !student.active);
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  async function bulkOp(operation) {
    const ids = [...selected];
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.students.bulk(operation, ids);
      setSelected(new Set());
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  function sortBy(col) {
    const same = urlState.sort === col;
    setUrlState((s) => ({
      ...s, sort: col,
      sortDir: same ? (s.sortDir === 'asc' ? 'desc' : 'asc') : 'asc',
      page: 0,
    }));
  }

  function SortIcon({ col }) {
    if (urlState.sort !== col) return null;
    return <span style={{ marginLeft: 4, opacity: .6 }}>{urlState.sortDir === 'asc' ? '↑' : '↓'}</span>;
  }

  const loadGroupOptions = React.useCallback(async (q) => {
    const result = await api.core.groups.listPaged({ q, size: 20 });
    return (result?.content ?? []).map((g) => ({ id: g.id, label: `${g.code} — ${g.title}` }));
  }, [api]);

  if (loading && !page) {
    return <div className="page-container"><LoadingState /></div>;
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Справочник"
        eyebrowIcon="graduationCap"
        title="Студенты"
        description="Студенты становятся строками ведомости"
        actions={(
          <>
            <input
              ref={importFileRef}
              type="file"
              accept=".xlsx"
              style={{ display: 'none' }}
              onChange={handleImportFile}
            />
            <Button tone="secondary" icon="spreadsheet" onClick={() => setImportState({ showInfo: true })}>
              Импорт из Excel
            </Button>
            <Button tone="primary" icon="plus" onClick={() => setEditing({})}>
              Добавить студента
            </Button>
          </>
        )}
      />

      <ErrorPanel error={error || mutationError} />

      <Card style={{ flex: 1, display: 'flex', flexDirection: 'column', minHeight: 0, overflow: 'hidden' }}>
        <div className="toolbar" style={{ padding: '14px 18px', flexWrap: 'wrap', gap: 8, flexShrink: 0 }}>
          <SearchBox
            value={localQ}
            onChange={handleQChange}
            placeholder="Поиск по ФИО или email"
          />

          <GroupFilterSelect
            value={urlState.groupId}
            onChange={(v) => setUrlState((s) => ({ ...s, groupId: v, page: 0 }))}
            loadOptions={loadGroupOptions}
          />

          <SegmentedControl
            value={urlState.active || 'ALL'}
            onChange={(v) => setUrlState((s) => ({ ...s, active: v === 'ALL' ? '' : v, page: 0 }))}
            options={[
              { value: 'ALL', label: 'Все' },
              { value: 'true', label: 'Активные' },
              { value: 'false', label: 'Неактивные' },
            ]}
          />
        </div>

        <div className="table-scroll">
        <Table
          headers={[
            <th key="chk" style={{ width: 36, padding: '8px 10px' }}>
              <input type="checkbox" checked={allOnPageSelected} onChange={toggleSelectAll} style={{ cursor: 'pointer' }} />
            </th>,
            <th key="name" style={{ cursor: 'pointer' }} onClick={() => sortBy('fullName')}>
              ФИО <SortIcon col="fullName" />
            </th>,
            <th key="email" style={{ cursor: 'pointer' }} onClick={() => sortBy('email')}>
              Email <SortIcon col="email" />
            </th>,
            'Подгруппа',
            'Группы',
            <th key="status" style={{ cursor: 'pointer' }} onClick={() => sortBy('active')}>
              Статус <SortIcon col="active" />
            </th>,
            { label: 'Действия', align: 'right' },
          ]}
          empty="Ничего не найдено"
          emptyIcon="graduationCap"
        >
          {rows.map((student) => (
            <tr key={student.id} style={{ opacity: busy ? .6 : 1 }}>
              <td style={{ padding: '8px 10px' }}>
                <input
                  type="checkbox"
                  checked={selected.has(student.id)}
                  onChange={() => toggleSelect(student.id)}
                  style={{ cursor: 'pointer' }}
                />
              </td>
              <td style={{ fontWeight: 600 }}>{student.fullName}</td>
              <td className="mono-cell">{student.email || '—'}</td>
              <td>{student.subgroup || '—'}</td>
              <td>
                {(student.groupCodes || []).length
                  ? (student.groupCodes || []).map((code) => (
                    <Badge key={code} tone="brand" dot>{code}</Badge>
                  ))
                  : <span className="muted">—</span>}
              </td>
              <td>
                <Badge tone={student.active ? 'success' : 'muted'} dot>
                  {student.active ? 'Активен' : 'Неактивен'}
                </Badge>
              </td>
              <td className="td-actions">
                <RowActions>
                  <IconButton
                    icon={student.active ? 'userX' : 'userCheck'}
                    title={student.active ? 'Деактивировать' : 'Активировать'}
                    tone={student.active ? 'muted' : 'success'}
                    onClick={() => setConfirm({
                      title: student.active ? 'Деактивировать студента?' : 'Активировать студента?',
                      description: `${student.fullName}. ${student.active ? 'Неактивные студенты не попадают в ведомости.' : ''}`,
                      confirmText: student.active ? 'Деактивировать' : 'Активировать',
                      tone: student.active ? 'danger' : 'primary',
                      onConfirm: () => toggleStatus(student),
                    })}
                  />
                  <IconButton icon="edit" title="Изменить" onClick={() => setEditing(student)} />
                  <IconButton
                    icon="trash"
                    tone="danger-ghost"
                    title="Удалить"
                    onClick={() => setConfirm({
                      title: 'Удалить студента?',
                      description: `«${student.fullName}» будет удалён безвозвратно.`,
                      confirmText: 'Удалить',
                      tone: 'danger',
                      onConfirm: () => remove(student.id),
                    })}
                  />
                </RowActions>
              </td>
            </tr>
          ))}
        </Table>
        </div>

        {page && (
          <Pagination
            page={page.page}
            totalPages={page.totalPages}
            size={page.size}
            totalElements={page.totalElements}
            onPageChange={(p) => setUrlState((s) => ({ ...s, page: p }))}
            onSizeChange={(s) => setUrlState((u) => ({ ...u, size: s, page: 0 }))}
          />
        )}
      </Card>

      <BulkActionBar
        count={selected.size}
        onClear={() => setSelected(new Set())}
        actions={(
          <>
            <BulkButton icon="userCheck" onClick={() => setConfirm({
              title: `Активировать ${selected.size} студентов?`,
              confirmText: 'Активировать',
              tone: 'primary',
              onConfirm: () => bulkOp('ACTIVATE'),
            })}>
              Активировать
            </BulkButton>
            <BulkButton icon="userX" onClick={() => setConfirm({
              title: `Деактивировать ${selected.size} студентов?`,
              description: 'Неактивные студенты не участвуют в генерации ведомостей.',
              confirmText: 'Деактивировать',
              tone: 'danger',
              onConfirm: () => bulkOp('DEACTIVATE'),
            })}>
              Деактивировать
            </BulkButton>
            <BulkButton icon="trash" tone="danger" onClick={() => setConfirm({
              title: `Удалить ${selected.size} студентов?`,
              description: 'Это действие необратимо.',
              confirmText: 'Удалить всех',
              tone: 'danger',
              onConfirm: () => bulkOp('DELETE'),
            })}>
              Удалить
            </BulkButton>
          </>
        )}
      />

      {editing && (
        <StudentModal
          student={editing}
          onClose={() => setEditing(null)}
          onSave={handleSave}
          busy={busy}
        />
      )}

      {confirm && (
        <ConfirmModal
          title={confirm.title}
          description={confirm.description}
          confirmText={confirm.confirmText || 'Подтвердить'}
          tone={confirm.tone || 'danger'}
          busy={busy}
          onConfirm={confirm.onConfirm}
          onClose={() => setConfirm(null)}
        />
      )}

      {importState && (
        <ImportResultModal
          state={importState}
          onClose={() => setImportState(null)}
          onPickFile={() => importFileRef.current?.click()}
        />
      )}
    </div>
  );
}

function GroupFilterSelect({ value, onChange, loadOptions }) {
  const [options, setOptions] = React.useState([]);
  React.useEffect(() => {
    loadOptions('').then(setOptions).catch(() => {});
  }, [loadOptions]);

  return (
    <select
      value={value || ''}
      onChange={(e) => onChange(e.target.value || '')}
      style={{ maxWidth: 220, fontSize: 13 }}
    >
      <option value="">Все группы</option>
      {options.map((o) => <option key={o.id} value={o.id}>{o.label}</option>)}
    </select>
  );
}

function StudentModal({ student, onClose, onSave, busy }) {
  const form = useForm({
    id: student.id,
    name: student.fullName || student.name || '',
    email: student.email || '',
    subgroup: student.subgroup || '',
    status: student.active !== false && student.status !== false,
  });

  return (
    <FormModal
      title={student.id ? 'Редактировать студента' : 'Новый студент'}
      description="Запись справочника студентов."
      onClose={onClose}
      onSubmit={(e) => { e.preventDefault(); onSave(form.values); }}
      submitIcon={student.id ? 'check' : 'plus'}
      submitText={busy ? 'Сохранение…' : (student.id ? 'Сохранить' : 'Добавить')}
    >
      <TextInput label="ФИО" required {...form.bind('name')} />
      <div className="form-grid cols-2">
        <TextInput label="Email" type="email" {...form.bind('email')} />
        <TextInput label="Подгруппа" {...form.bind('subgroup')} />
      </div>
      <Checkbox
        label="Активен"
        checked={form.values.status}
        onChange={(value) => form.update('status', value)}
        hint="Неактивные студенты не участвуют в генерации ведомостей"
      />
    </FormModal>
  );
}

function ImportResultModal({ state, onClose, onPickFile }) {
  const showInfo  = Boolean(state.showInfo);
  const uploading = Boolean(state.uploading);
  const result    = state.result;
  const error     = state.error;
  const safeClose = uploading ? () => {} : onClose;

  return (
    <FormModal
      title="Импорт из Excel"
      description={
        showInfo
          ? 'Подготовьте файл в нужном формате, затем выберите его.'
          : uploading
            ? 'Файл загружается, подождите…'
            : result
              ? 'Файл обработан. Таблица обновлена.'
              : 'При обработке файла возникла ошибка.'
      }
      onClose={safeClose}
      onSubmit={(e) => { e.preventDefault(); if (showInfo) onPickFile(); else safeClose(); }}
      submitIcon={showInfo ? 'spreadsheet' : uploading ? undefined : 'check'}
      submitText={showInfo ? 'Выбрать файл…' : uploading ? 'Загрузка…' : 'Закрыть'}
      cancelText={showInfo || error ? 'Отмена' : undefined}
    >
      {showInfo && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16, fontSize: 13 }}>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', border: '1px solid var(--c-border, #e2e8f0)', borderRadius: 6, overflow: 'hidden' }}>
            <div style={{ background: 'var(--c-surface-raised, #f5f5f5)', padding: '6px 12px', fontFamily: 'monospace', fontWeight: 700, textAlign: 'center', borderBottom: '1px solid var(--c-border, #e2e8f0)', borderRight: '1px solid var(--c-border, #e2e8f0)' }}>A</div>
            <div style={{ background: 'var(--c-surface-raised, #f5f5f5)', padding: '6px 12px', fontFamily: 'monospace', fontWeight: 700, textAlign: 'center', borderBottom: '1px solid var(--c-border, #e2e8f0)' }}>B</div>
            <div style={{ padding: '8px 12px', textAlign: 'center', borderRight: '1px solid var(--c-border, #e2e8f0)' }}>
              ФИО <span style={{ color: 'var(--c-danger, #e53e3e)', fontWeight: 600 }}>*</span>
            </div>
            <div style={{ padding: '8px 12px', textAlign: 'center', color: 'var(--c-muted, #718096)' }}>
              Email
            </div>
          </div>
          <ul style={{ margin: 0, paddingLeft: 18, display: 'flex', flexDirection: 'column', gap: 4, color: 'var(--c-muted, #718096)' }}>
            <li>Формат файла: <code>.xlsx</code></li>
          </ul>
        </div>
      )}

      {uploading && <LoadingState />}

      {result && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2,1fr)', gap: 12 }}>
            <StatCard tone="success" icon="userCheck" label="Добавлено" value={result.created} />
            <StatCard tone="raw"     icon="minus"     label="Пропущено" value={result.skipped} />
          </div>
          {result.errors?.length > 0 && (
            <div>
              <p style={{ fontWeight: 600, marginBottom: 6, fontSize: 13, color: 'var(--c-danger)' }}>
                Строки с ошибками ({result.errors.length}):
              </p>
              <ul style={{ margin: 0, paddingLeft: 18, fontSize: 13, display: 'flex', flexDirection: 'column', gap: 3 }}>
                {result.errors.map((msg, i) => (
                  <li key={i} style={{ color: 'var(--c-danger)' }}>{msg}</li>
                ))}
              </ul>
            </div>
          )}
        </div>
      )}

      {error && <ErrorPanel error={error} />}
    </FormModal>
  );
}
