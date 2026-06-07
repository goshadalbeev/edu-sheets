import React from 'react';
import { useAuth } from '../app/AuthProvider';
import { useCoreData, useForm, findById } from '../shared/store';
import { fullName, label } from '../shared/constants';
import {
  Badge, Button, ButtonLink, Card, EmptyState, ErrorPanel,
  IconButton, LoadingState, PageHeader, SelectInput, TextArea, TextInput,
} from '../shared/ui';
import { FormModal, MultiSelect, EnumOptions, options as _opts } from './_shared';

const options = _opts;

function examStripeClass(examType) {
  switch (examType) {
    case 'EXAM': return 'exam';
    case 'PASS': return 'pass';
    case 'SCORE': return 'score';
    default: return '';
  }
}

export function OfferingsPage() {
  const { api, user } = useAuth();
  const { data, loading, error, refetch } = useCoreData();
  const [editing, setEditing] = React.useState(null);
  const [busy, setBusy] = React.useState(false);
  const [mutationError, setMutationError] = React.useState(null);

  function teacherName(teacherId) {
    if (!teacherId) return fullName(user);
    const teacher = data.teachers.find((t) => t.id === teacherId);
    return teacher?.fullName || fullName(user);
  }

  async function handleSave(offering) {
    setBusy(true);
    setMutationError(null);
    try {
      let savedId = offering.id;
      if (offering.id) {
        await api.core.offerings.update(offering.id, {
          title: offering.title,
          faculty: offering.faculty || null,
          setFaculty: true,
          teacherId: offering.teacherId || null,
          setTeacher: true,
          examType: offering.examType || null,
          setExamType: true,
          description: offering.description || null,
          setDescription: true,
          archive: null,
        });
      } else {
        const created = await api.core.offerings.create({
          title: offering.title,
          faculty: offering.faculty || null,
          semester: offering.semester,
          academicYear: offering.academicYear,
          teacherId: offering.teacherId || null,
          examType: offering.examType || null,
          description: offering.description || null,
        });
        savedId = created.id;
      }
      const current = offering.id
        ? findById(data.offerings, offering.id)
        : null;
      const prevIds = new Set(current?.groupIds || []);
      const nextIds = new Set(offering.groupIds || []);
      for (const gid of nextIds) {
        if (!prevIds.has(gid)) await api.core.offerings.attachGroup(savedId, gid);
      }
      for (const gid of prevIds) {
        if (!nextIds.has(gid)) await api.core.offerings.detachGroup(savedId, gid);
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
    if (!window.confirm('Удалить дисциплину?')) return;
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.offerings.remove(id);
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
    }
  }

  if (loading && data.offerings.length === 0) {
    return <div className="page-container"><LoadingState /></div>;
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Справочник"
        eyebrowIcon="book"
        title="Дисциплины"
        description="Из дисциплины собираются ведомости для выбранных групп"
        actions={<Button tone="primary" icon="plus" onClick={() => setEditing({})}>Создать дисциплину</Button>}
      />

      <ErrorPanel error={error || mutationError} />

      {data.offerings.length === 0 ? (
        <Card>
          <EmptyState
            icon="book"
            title="Ещё нет дисциплин"
            description="Создайте первую дисциплину."
            action={<Button tone="primary" icon="plus" onClick={() => setEditing({})}>Создать дисциплину</Button>}
          />
        </Card>
      ) : (
        <div className="grid auto-340">
          {data.offerings.map((offering) => {
            const groups = offering.groupIds.map((id) => findById(data.groups, id)).filter(Boolean);
            const studentCount = groups.reduce((sum, g) => sum + (g?.studentIds?.length || 0), 0);
            return (
              <section key={offering.id} className="offering-card card hoverable">
                <div className={`oc-stripe ${examStripeClass(offering.examType)}`} />
                <div className="oc-body">
                  <div className="oc-title">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 2 }}>
                      <span className="small">{offering.academicYear}</span>
                    </div>
                    <h3>{offering.title}</h3>
                    <div className="muted">{offering.faculty || 'Факультет не указан'}</div>
                  </div>
                  <div className="oc-meta">
                    <Badge tone="brand" icon="calendar">{label(offering.semester, 'semester')}</Badge>
                    {offering.examType && (
                      <Badge
                        tone={offering.examType === 'EXAM' ? 'danger' : offering.examType === 'PASS' ? 'info' : 'success'}
                        icon="shield"
                      >
                        {label(offering.examType, 'examType')}
                      </Badge>
                    )}
                    <Badge tone="muted" icon="users">{studentCount} студ.</Badge>
                  </div>
                  <div className="oc-kv">
                    <span className="muted">Преподаватель</span>
                    <span>{teacherName(offering.teacherId)}</span>
                    <span className="muted">Группы</span>
                    <span>{groups.map((g) => g.code).join(', ') || <span className="muted">не выбраны</span>}</span>
                  </div>
                  {offering.description && (
                    <p style={{ color: 'var(--text-muted)', fontSize: 13, lineHeight: 1.5 }}>{offering.description}</p>
                  )}
                </div>
                <div className="oc-footer">
                  <div style={{ display: 'flex', gap: 6 }}>
                    <IconButton icon="edit" title="Изменить" onClick={() => setEditing(offering)} />
                    <IconButton icon="trash" tone="danger-ghost" title="Удалить" onClick={() => remove(offering.id)} />
                  </div>
                  <ButtonLink to="/statements/generate" tone="primary" size="sm" icon="wand" iconAfter="arrowRight">
                    Собрать ведомость
                  </ButtonLink>
                </div>
              </section>
            );
          })}
        </div>
      )}

      {editing && (
        <OfferingModal
          offering={editing}
          groups={data.groups}
          teachers={data.teachers}
          currentUserName={fullName(user)}
          onClose={() => setEditing(null)}
          onSave={handleSave}
          busy={busy}
        />
      )}
    </div>
  );
}

function OfferingModal({ offering, groups, teachers, currentUserName, onClose, onSave, busy }) {
  const form = useForm({
    id: offering.id,
    title: offering.title || '',
    faculty: offering.faculty || '',
    semester: offering.semester || 'AUTUMN',
    academicYear: offering.academicYear || '2025/2026',
    examType: offering.examType || '',
    description: offering.description || '',
    groupIds: offering.groupIds || [],
    teacherId: offering.teacherId || '',
  });
  return (
    <FormModal
      title={offering.id ? 'Редактировать дисциплину' : 'Новая дисциплина'}
      description="Кто ведёт курс, когда и для каких групп. Эти данные попадут в шапку будущей ведомости."
      onClose={onClose}
      onSubmit={(event) => {
        event.preventDefault();
        onSave({
          ...form.values,
          teacherId: form.values.teacherId ? Number(form.values.teacherId) : null,
        });
      }}
      wide
      submitIcon={offering.id ? 'check' : 'plus'}
      submitText={busy ? 'Сохранение…' : (offering.id ? 'Сохранить' : 'Создать')}
    >
      <TextInput label="Название дисциплины" required {...form.bind('title')} />

      <div className="form-grid cols-2">
        <SelectInput label="Преподаватель" {...form.bind('teacherId')}>
          <option value="">— {currentUserName} (по умолчанию) —</option>
          {teachers.map((t) => <option key={t.id} value={t.id}>{t.fullName}</option>)}
        </SelectInput>
        <TextInput label="Факультет" {...form.bind('faculty')} />
      </div>

      <div className="form-grid cols-2">
        <SelectInput label="Семестр" required {...form.bind('semester')}>
          <EnumOptions values={options.semesters} group="semester" />
        </SelectInput>
        <TextInput label="Учебный год" required placeholder="2025/2026" {...form.bind('academicYear')} />
      </div>

      <SelectInput label="Форма итоговой аттестации" hint="Подходящие шаблоны - только с данным типом формы итоговой аттестации" {...form.bind('examType')}>
        <option value="">— не указана —</option>
        <EnumOptions values={options.examTypes} group="examType" />
      </SelectInput>

      <MultiSelect
        label="Учебные группы"
        hint="Студенты этих групп станут строками ведомости"
        value={form.values.groupIds}
        items={groups}
        getLabel={(group) => `${group.code} · ${group.title} · ${group.studentIds.length} студ.`}
        onChange={(ids) => form.update('groupIds', ids)}
        emptyHint="Сначала создайте учебную группу"
      />

      <TextArea label="Описание" hint="Краткое описание дисциплины" {...form.bind('description')} />
    </FormModal>
  );
}
