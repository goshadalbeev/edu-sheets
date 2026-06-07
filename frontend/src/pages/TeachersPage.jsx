import React from 'react';
import { useAuth } from '../app/AuthProvider';
import { useTeachers, useForm } from '../shared/store';
import {
  Button, Card, ConfirmModal, ErrorPanel, IconButton, LoadingState,
  PageHeader, SearchBox, Table, TextInput,
} from '../shared/ui';
import { FormModal, RowActions } from './_shared';

export function TeachersPage() {
  const { api } = useAuth();
  const { data: teachers, loading, error, refetch } = useTeachers();

  const [q, setQ] = React.useState('');

  const rows = React.useMemo(() => {
    const list = teachers ?? [];
    if (!q.trim()) return list;
    const lower = q.trim().toLowerCase();
    return list.filter(
      (t) =>
        t.fullName?.toLowerCase().includes(lower) ||
        t.email?.toLowerCase().includes(lower) ||
        t.department?.toLowerCase().includes(lower),
    );
  }, [teachers, q]);

  const [editing, setEditing] = React.useState(null);
  const [confirm, setConfirm] = React.useState(null);
  const [busy, setBusy] = React.useState(false);
  const [mutationError, setMutationError] = React.useState(null);

  const form = useForm({ fullName: '', email: '', department: '' });

  function openCreate() {
    form.setValues({ fullName: '', email: '', department: '' });
    setMutationError(null);
    setEditing({ isNew: true });
  }

  function openEdit(teacher) {
    form.setValues({
      fullName: teacher.fullName ?? '',
      email: teacher.email ?? '',
      department: teacher.department ?? '',
    });
    setMutationError(null);
    setEditing(teacher);
  }

  function closeModal() {
    setEditing(null);
    setMutationError(null);
  }

  async function handleSave(e) {
    e.preventDefault();
    setBusy(true);
    setMutationError(null);
    try {
      const payload = {
        fullName: form.values.fullName.trim(),
        email: form.values.email.trim() || null,
        department: form.values.department.trim() || null,
      };
      if (editing?.id) {
        await api.core.teachers.update(editing.id, payload);
      } else {
        await api.core.teachers.create(payload);
      }
      setEditing(null);
      await refetch();
    } catch (err) {
      setMutationError(err.message ?? 'Ошибка при сохранении');
    } finally {
      setBusy(false);
    }
  }

  async function doDelete(id) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.teachers.remove(id);
      setConfirm(null);
      await refetch();
    } catch (err) {
      setConfirm(null);
      setMutationError(err.message ?? 'Ошибка при удалении');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Справочник"
        eyebrowIcon="users"
        title="Преподаватели"
        description="Список преподавателей"
        actions={
          <Button tone="primary" icon="plus" onClick={openCreate}>
            Добавить
          </Button>
        }
      />

      <ErrorPanel error={error || (mutationError ? { message: mutationError } : null)} />

      <Card style={{ flex: 1, display: 'flex', flexDirection: 'column', minHeight: 0, overflow: 'hidden' }}>
        <div className="toolbar" style={{ padding: '14px 18px', flexShrink: 0 }}>
          <SearchBox
            value={q}
            onChange={setQ}
            placeholder="Поиск по ФИО, email или кафедре…"
          />
        </div>

        <div className="table-scroll">
          <Table
            headers={[
              'ФИО',
              'Email',
              'Факультет',
              { label: 'Действия', align: 'right' },
            ]}
            empty={q ? 'Ничего не найдено' : 'Преподаватели не добавлены'}
            emptyIcon="users"
          >
            {loading && !teachers && (
              <tr>
                <td colSpan={4} style={{ textAlign: 'center', padding: '40px 0' }}>
                  <LoadingState />
                </td>
              </tr>
            )}
            {rows.map((teacher) => (
              <tr key={teacher.id} style={{ opacity: loading ? 0.6 : 1 }}>
                <td style={{ fontWeight: 500 }}>{teacher.fullName}</td>
                <td className="mono-cell">{teacher.email || '—'}</td>
                <td>{teacher.department || <span className="muted">—</span>}</td>
                <td className="td-actions">
                  <RowActions>
                    <IconButton
                      icon="edit"
                      title="Редактировать"
                      onClick={() => openEdit(teacher)}
                    />
                    <IconButton
                      icon="trash"
                      title="Удалить"
                      tone="danger-ghost"
                      onClick={() => setConfirm({
                        title: `Удалить «${teacher.fullName}»?`,
                        description: 'Преподаватель будет удалён. Если он привязан к дисциплинам — удаление будет отклонено.',
                        onConfirm: () => doDelete(teacher.id),
                      })}
                    />
                  </RowActions>
                </td>
              </tr>
            ))}
          </Table>
        </div>
      </Card>

      {editing && (
        <FormModal
          title={editing.id ? 'Редактировать преподавателя' : 'Новый преподаватель'}
          onClose={closeModal}
          onSubmit={handleSave}
          submitText={busy ? 'Сохраняем…' : 'Сохранить'}
        >
          <TextInput
            label="ФИО *"
            required
            autoFocus
            {...form.bind('fullName')}
          />
          <TextInput
            label="Email"
            type="email"
            {...form.bind('email')}
          />
          <TextInput
            label="Факультет"
            {...form.bind('department')}
          />
          {mutationError && (
            <div style={{ color: 'var(--c-danger, #e53e3e)', fontSize: 13, marginTop: 4 }}>
              {mutationError}
            </div>
          )}
        </FormModal>
      )}

      {confirm && (
        <ConfirmModal
          title={confirm.title}
          description={confirm.description}
          confirmText="Удалить"
          tone="danger"
          onConfirm={confirm.onConfirm}
          onClose={() => setConfirm(null)}
          busy={busy}
        />
      )}
    </div>
  );
}
