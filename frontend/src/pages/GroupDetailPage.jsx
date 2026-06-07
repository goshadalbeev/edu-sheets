import React from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../app/AuthProvider';
import { useGroup, useGroupMembers } from '../shared/store';
import {
  Badge, BulkActionBar, BulkButton, Button, Card, CardBody, CardHeader,
  ConfirmModal, EmptyState, ErrorPanel, IconButton, LoadingState,
  PageHeader, Pagination, SearchBox, SegmentedControl, StatCard,
  Table, Tabs, TransferList,
} from '../shared/ui';
import { RowActions } from './_shared';

export function GroupDetailPage() {
  const { id } = useParams();
  const groupId = Number(id);
  const navigate = useNavigate();
  const { api } = useAuth();

  const { data: group, loading: groupLoading, error: groupError, refetch: refetchGroup } = useGroup(groupId);

  const [tab, setTab] = React.useState('members');
  const [memberQ, setMemberQ] = React.useState('');
  const [debouncedQ, setDebouncedQ] = React.useState('');
  const [activeFilter, setActiveFilter] = React.useState('ALL');
  const [membersPage, setMembersPage] = React.useState(0);
  const [membersSize] = React.useState(50);
  const debounceRef = React.useRef(null);

  function handleMemberSearch(q) {
    setMemberQ(q);
    clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      setDebouncedQ(q);
      setMembersPage(0);
    }, 300);
  }

  const membersParams = React.useMemo(() => ({
    q: debouncedQ || undefined,
    active: activeFilter === 'ALL' ? undefined : activeFilter === 'ACTIVE',
    page: membersPage,
    size: membersSize,
  }), [debouncedQ, activeFilter, membersPage, membersSize]);

  const { data: membersPage_, loading: membersLoading, error: membersError, refetch: refetchMembers } = useGroupMembers(groupId, membersParams);

  const memberRows = membersPage_?.content ?? [];

  const [selected, setSelected] = React.useState(new Set());
  const allSelected = memberRows.length > 0 && memberRows.every((r) => selected.has(r.id));

  function toggleSelectAll() {
    if (allSelected) setSelected(new Set());
    else setSelected(new Set(memberRows.map((r) => r.id)));
  }

  function toggleSelect(id) {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id); else next.add(id);
      return next;
    });
  }

  const [busy, setBusy] = React.useState(false);
  const [mutationError, setMutationError] = React.useState(null);
  const [confirm, setConfirm] = React.useState(null);
  const [showTransferList, setShowTransferList] = React.useState(false);

  async function expelStudents(ids) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.groups.batchMembers(groupId, { add: [], remove: ids });
      setSelected(new Set());
      await Promise.all([refetchGroup(), refetchMembers()]);
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  async function bulkDeactivate(ids) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.students.bulk('DEACTIVATE', ids);
      setSelected(new Set());
      await refetchMembers();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  async function toggleStudentStatus(student) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.students.setStatus(student.id, !student.active);
      await refetchMembers();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  const loadStudentOptions = React.useCallback(async (q) => {
    const result = await api.core.students.listPaged({ q, size: 30 });
    return (result?.content ?? []).map((s) => ({
      id: s.id,
      label: `${s.fullName}${s.subgroup ? ` · п/гр. ${s.subgroup}` : ''}${s.active ? '' : ' (неакт.)'}`,
    }));
  }, [api]);

  async function handleBatchSave(add, remove) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.groups.batchMembers(groupId, { add, remove });
      setShowTransferList(false);
      await Promise.all([refetchGroup(), refetchMembers()]);
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
    }
  }

  if (groupLoading && !group) {
    return <div className="page-container"><LoadingState /></div>;
  }

  if (groupError) {
    return (
      <div className="page-container">
        <ErrorPanel error={groupError} />
        <Button onClick={() => navigate('/academic/groups')} icon="arrowLeft">К списку групп</Button>
      </div>
    );
  }

  const currentMemberIds = group?.activeStudentIds ?? [];

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Учебные группы"
        eyebrowIcon="users"
        title={group ? `${group.code} — ${group.title}` : '…'}
        description={[group?.faculty, group?.memberCount != null ? `${group.memberCount} студентов` : ''].filter(Boolean).join(' · ')}
        actions={(
          <Button icon="arrowLeft" onClick={() => navigate('/academic/groups')}>
            К списку групп
          </Button>
        )}
      />

      <ErrorPanel error={mutationError} />

      {group && (
        <div className="grid cols-3" style={{ marginBottom: 16 }}>
          <StatCard tone="raw" icon="users" label="Студентов" value={group.memberCount} />
          <StatCard tone="raw" icon="graduationCap" label="Статус группы"
            value={
              <Badge tone={group.status === 'ACTIVE' ? 'success' : 'muted'} dot>
                {group.status === 'ACTIVE' ? 'Активна' : 'Архив'}
              </Badge>
            }
          />
          <StatCard tone="raw" icon="users" label="Факультет" value={group.faculty || '—'} />
        </div>
      )}

      <Tabs
        value={tab}
        onChange={setTab}
        tabs={[
          { value: 'members', label: 'Состав', icon: 'users' },
          { value: 'preview', label: 'Предпросмотр ведомости', icon: 'rows' },
        ]}
      />

      {tab === 'members' && (
        <Card>
          <div className="toolbar" style={{ padding: '14px 18px', gap: 8 }}>
            <SearchBox
              value={memberQ}
              onChange={handleMemberSearch}
              placeholder="Поиск по ФИО или email"
            />
            <SegmentedControl
              value={activeFilter}
              onChange={(v) => { setActiveFilter(v); setMembersPage(0); }}
              options={[
                { value: 'ALL', label: 'Все' },
                { value: 'ACTIVE', label: 'Активные' },
                { value: 'INACTIVE', label: 'Неактивные' },
              ]}
            />
            <div className="spacer" />
            <Button icon="plus" tone="primary" onClick={() => setShowTransferList(true)}>
              Добавить студентов
            </Button>
          </div>

          <Table
            headers={[
              <th key="chk" style={{ width: 36, padding: '8px 10px' }}>
                <input type="checkbox" checked={allSelected} onChange={toggleSelectAll} style={{ cursor: 'pointer' }} />
              </th>,
              '#',
              'ФИО',
              'Email',
              'Подгруппа',
              'Статус',
              { label: 'Действия', align: 'right' },
            ]}
            empty="Нет студентов в группе"
            emptyIcon="users"
          >
            {memberRows.map((student, index) => (
              <tr key={student.id}>
                <td style={{ padding: '8px 10px' }}>
                  <input
                    type="checkbox"
                    checked={selected.has(student.id)}
                    onChange={() => toggleSelect(student.id)}
                    style={{ cursor: 'pointer' }}
                  />
                </td>
                <td className="mono-cell" style={{ color: 'var(--text-muted)' }}>
                  {membersPage * membersSize + index + 1}
                </td>
                <td style={{ fontWeight: 600 }}>{student.fullName}</td>
                <td className="mono-cell">{student.email || '—'}</td>
                <td>{student.subgroup || '—'}</td>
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
                      onClick={() => setConfirm({
                        title: student.active ? 'Деактивировать студента?' : 'Активировать студента?',
                        description: student.fullName,
                        confirmText: student.active ? 'Деактивировать' : 'Активировать',
                        tone: student.active ? 'danger' : 'primary',
                        onConfirm: () => toggleStudentStatus(student),
                      })}
                    />
                    <IconButton
                      icon="trash"
                      tone="danger-ghost"
                      title="Исключить из группы"
                      onClick={() => setConfirm({
                        title: 'Исключить студента из группы?',
                        description: `«${student.fullName}» останется в системе, но будет исключён из этой группы.`,
                        confirmText: 'Исключить',
                        tone: 'danger',
                        onConfirm: () => expelStudents([student.id]),
                      })}
                    />
                  </RowActions>
                </td>
              </tr>
            ))}
          </Table>

          {membersPage_ && (
            <Pagination
              page={membersPage_?.page ?? 0}
              totalPages={membersPage_?.totalPages ?? 1}
              size={membersPage_?.size ?? membersSize}
              totalElements={membersPage_?.totalElements ?? 0}
              onPageChange={setMembersPage}
            />
          )}
        </Card>
      )}

      {tab === 'preview' && (
        <Card>
          <CardHeader icon="rows" title="Предпросмотр строк ведомости" description="Как студенты будут выглядеть в таблице" />
          <Table headers={['#', 'ФИО', 'Email', 'Подгруппа', 'Статус']}>
            {memberRows.map((student, index) => (
              <tr key={student.id}>
                <td className="mono-cell" style={{ color: 'var(--text-muted)' }}>
                  {membersPage * membersSize + index + 1}
                </td>
                <td style={{ fontWeight: 600 }}>{student.fullName}</td>
                <td className="mono-cell">{student.email || '—'}</td>
                <td>{student.subgroup || '—'}</td>
                <td>
                  <Badge tone={student.active ? 'success' : 'muted'} dot>
                    {student.active ? 'Активен' : 'Неактивен'}
                  </Badge>
                </td>
              </tr>
            ))}
          </Table>
          {membersPage_ && (
            <Pagination
              page={membersPage_?.page ?? 0}
              totalPages={membersPage_?.totalPages ?? 1}
              size={membersPage_?.size ?? membersSize}
              totalElements={membersPage_?.totalElements ?? 0}
              onPageChange={setMembersPage}
            />
          )}
        </Card>
      )}

      <BulkActionBar
        count={selected.size}
        onClear={() => setSelected(new Set())}
        actions={(
          <>
            <BulkButton icon="userX" onClick={() => setConfirm({
              title: `Деактивировать ${selected.size} студентов?`,
              description: 'Неактивные студенты не участвуют в генерации ведомостей.',
              confirmText: 'Деактивировать',
              tone: 'danger',
              onConfirm: () => bulkDeactivate([...selected]),
            })}>
              Деактивировать
            </BulkButton>
            <BulkButton icon="trash" tone="danger" onClick={() => setConfirm({
              title: `Исключить ${selected.size} студентов из группы?`,
              description: 'Студенты останутся в системе.',
              confirmText: 'Исключить',
              tone: 'danger',
              onConfirm: () => expelStudents([...selected]),
            })}>
              Исключить из группы
            </BulkButton>
          </>
        )}
      />

      {showTransferList && (
        <TransferList
          title={`Состав группы ${group?.code}`}
          currentIds={currentMemberIds}
          loadOptions={loadStudentOptions}
          onSave={handleBatchSave}
          onClose={() => setShowTransferList(false)}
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
