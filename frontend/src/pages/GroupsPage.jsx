import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../app/AuthProvider';
import { useGroups, useForm } from '../shared/store';
import { useUrlState } from '../shared/useUrlState';
import {
  Badge, Button, Card, ConfirmModal, ErrorPanel,
  IconButton, LoadingState, PageHeader, Pagination, SearchBox,
  Table, TextInput,
} from '../shared/ui';
import { FormModal, RowActions } from './_shared';

const URL_DEFAULTS = {
  q: '',
  faculty: '',
  page: 0,
  size: 50,
  sort: 'code',
  sortDir: 'asc',
};

export function GroupsPage() {
  const { api } = useAuth();
  const navigate = useNavigate();

  const [urlState, setUrlState] = useUrlState(URL_DEFAULTS);

  const [localQ, setLocalQ] = React.useState(urlState.q || '');
  const debounceRef = React.useRef(null);

  function handleQChange(q) {
    setLocalQ(q);
    clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      setUrlState((s) => ({ ...s, q, page: 0 }));
    }, 300);
  }

  const params = React.useMemo(() => ({
    q: urlState.q || undefined,
    faculty: urlState.faculty || undefined,
    page: Number(urlState.page) || 0,
    size: Number(urlState.size) || 50,
    sort: urlState.sort || 'code',
    sortDir: urlState.sortDir || 'asc',
  }), [urlState]);

  const { data: page, loading, error, refetch } = useGroups(params);

  const [editing, setEditing] = React.useState(null);
  const [confirm, setConfirm] = React.useState(null);
  const [busy, setBusy] = React.useState(false);
  const [mutationError, setMutationError] = React.useState(null);

  const rows = page?.content ?? [];

  async function handleSave(group) {
    setBusy(true);
    setMutationError(null);
    try {
      if (group.id) {
        await api.core.groups.update(group.id, {
          title: group.title,
          faculty: group.faculty || null,
          setFaculty: true,
          archive: null,
        });
      } else {
        await api.core.groups.create({
          code: group.code,
          title: group.title,
          faculty: group.faculty || null,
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
      await api.core.groups.remove(id);
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  async function toggleArchive(group) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.groups.update(group.id, { archive: group.status === 'ACTIVE' });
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

  if (loading && !page) {
    return <div className="page-container"><LoadingState /></div>;
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Справочник"
        eyebrowIcon="users"
        title="Учебные группы"
        description="Учебная группа определяет, какие студенты станут строками ведомости"
        actions={<Button tone="primary" icon="plus" onClick={() => setEditing({})}>Создать группу</Button>}
      />

      <ErrorPanel error={error || mutationError} />

      <Card style={{ flex: 1, display: 'flex', flexDirection: 'column', minHeight: 0, overflow: 'hidden' }}>
        <div className="toolbar" style={{ padding: '14px 18px', gap: 8, flexShrink: 0 }}>
          <SearchBox value={localQ} onChange={handleQChange} placeholder="Поиск по коду или названию" />
          <input
            type="text"
            className="input"
            placeholder="Факультет…"
            value={urlState.faculty || ''}
            onChange={(e) => setUrlState((s) => ({ ...s, faculty: e.target.value, page: 0 }))}
            style={{ maxWidth: 180, fontSize: 13 }}
          />
        </div>

        <div className="table-scroll">
        <Table
          headers={[
            <th key="code" style={{ cursor: 'pointer' }} onClick={() => sortBy('code')}>
              Код <SortIcon col="code" />
            </th>,
            <th key="title" style={{ cursor: 'pointer' }} onClick={() => sortBy('title')}>
              Название <SortIcon col="title" />
            </th>,
            'Факультет',
            <th key="members" style={{ cursor: 'pointer', textAlign: 'right' }} onClick={() => sortBy('memberCount')}>
              Студентов <SortIcon col="memberCount" />
            </th>,
            'Статус',
            { label: 'Действия', align: 'right' },
          ]}
          empty="Нет групп"
          emptyIcon="users"
        >
          {rows.map((group) => (
            <tr
              key={group.id}
              style={{ cursor: 'pointer' }}
              onClick={() => navigate(`/academic/groups/${group.id}`)}
            >
              <td style={{ fontWeight: 700 }}>{group.code}</td>
              <td>{group.title}</td>
              <td>{group.faculty || <span className="muted">—</span>}</td>
              <td style={{ textAlign: 'right', fontVariantNumeric: 'tabular-nums' }}>
                {group.memberCount}
              </td>
              <td>
                <Badge tone={group.status === 'ACTIVE' ? 'success' : 'muted'} dot>
                  {group.status === 'ACTIVE' ? 'Активна' : 'Архив'}
                </Badge>
              </td>
              <td className="td-actions" onClick={(e) => e.stopPropagation()}>
                <RowActions>
                  <IconButton icon="edit" title="Изменить" onClick={() => setEditing(group)} />
                  <IconButton
                    icon={group.status === 'ACTIVE' ? 'archive' : 'refresh'}
                    title={group.status === 'ACTIVE' ? 'Архивировать' : 'Восстановить'}
                    tone={group.status === 'ACTIVE' ? 'muted' : 'success'}
                    onClick={() => setConfirm({
                      title: group.status === 'ACTIVE' ? 'Архивировать группу?' : 'Восстановить группу?',
                      description: group.status === 'ACTIVE'
                        ? `Группа «${group.code}» будет помечена как архивная. Студенты останутся в системе.`
                        : `Группа «${group.code}» будет восстановлена из архива.`,
                      confirmText: group.status === 'ACTIVE' ? 'Архивировать' : 'Восстановить',
                      tone: group.status === 'ACTIVE' ? 'danger' : 'primary',
                      onConfirm: () => toggleArchive(group),
                    })}
                  />
                  <IconButton
                    icon="trash"
                    tone="danger-ghost"
                    title="Удалить насовсем"
                    onClick={() => setConfirm({
                      title: 'Удалить группу?',
                      description: `Группа «${group.code}» будет удалена безвозвратно. Студенты останутся в системе.`,
                      confirmText: 'Удалить',
                      tone: 'danger',
                      onConfirm: () => remove(group.id),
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

      {editing && (
        <GroupModal
          group={editing}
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
    </div>
  );
}

function GroupModal({ group, onClose, onSave, busy }) {
  const form = useForm({
    ...group,
    code: group.code || '',
    title: group.title || '',
    faculty: group.faculty || '',
  });
  return (
    <FormModal
      title={group.id ? 'Редактировать группу' : 'Новая учебная группа'}
      description="Учебная группа и её студенты."
      onClose={onClose}
      onSubmit={(event) => { event.preventDefault(); onSave(form.values); }}
      submitIcon={group.id ? 'check' : 'plus'}
      submitText={busy ? 'Сохранение…' : (group.id ? 'Сохранить' : 'Создать')}
    >
      <div className="form-grid cols-2">
        <TextInput label="Код группы" required hint="Например, ПИ-31" {...form.bind('code')} disabled={!!group.id} />
        <TextInput label="Факультет" {...form.bind('faculty')} />
      </div>
      <TextInput label="Название" required hint="Полное название группы" {...form.bind('title')} />
    </FormModal>
  );
}
