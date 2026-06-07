import React from 'react';
import { useAuth } from '../app/AuthProvider';

export function nextId(items) {
  return Math.max(0, ...items.map((item) => Number(item.id) || 0)) + 1;
}

export function findById(items, id) {
  if (!items) return undefined;
  return items.find((item) => String(item.id) === String(id));
}

export function currentVersion(data, template) {
  if (!template) return null;
  const list = data?.versions || [];
  return (
    list.find((v) => v.id === template.currentVersionId) ||
    list.find((v) => v.templateId === template.id) ||
    null
  );
}

export function draftVersionsFor(data, templateId) {
  return (data?.versions || []).filter(
    (v) => v.templateId === templateId && v.status === 'DRAFT',
  );
}

export function publishedVersionsFor(data, templateId) {
  return (data?.versions || [])
    .filter((v) => v.templateId === templateId && v.status === 'PUBLISHED')
    .sort((a, b) => b.number - a.number);
}

export function useForm(initial) {
  const [values, setValues] = React.useState(initial);
  const update = React.useCallback((name, value) => {
    setValues((current) => ({ ...current, [name]: value }));
  }, []);
  const bind = React.useCallback(
    (name) => ({
      value: values[name] ?? '',
      onChange: (event) => update(name, event.target.value),
    }),
    [values, update],
  );
  const bindNumber = React.useCallback(
    (name) => ({
      value: values[name] ?? '',
      onChange: (event) =>
        update(name, event.target.value === '' ? '' : Number(event.target.value)),
    }),
    [values, update],
  );
  return { values, update, setValues, bind, bindNumber };
}

function mapStudent(dto) {
  return {
    id: dto.id,
    name: dto.fullName,
    email: dto.email || '',
    status: dto.active !== false,
    subgroup: dto.subgroup || '',
    studentBookNumber: dto.studentBookNumber || '',
    createdAt: dto.createdAt,
    updatedAt: dto.updatedAt,
  };
}

function mapGroup(dto) {
  return {
    id: dto.id,
    code: dto.code,
    title: dto.title,
    faculty: dto.faculty || '',
    status: dto.status,
    studentIds: dto.activeStudentIds || [],
    createdAt: dto.createdAt,
  };
}

function mapOffering(dto) {
  return {
    id: dto.id,
    title: dto.title,
    faculty: dto.faculty || '',
    semester: dto.semester,
    academicYear: dto.academicYear,
    teacherId: dto.teacherId,
    examType: dto.examType,
    description: dto.description || '',
    status: dto.status,
    groupIds: dto.groupIds || [],
    createdAt: dto.createdAt,
    updatedAt: dto.updatedAt,
  };
}

function mapTeacher(dto) {
  return {
    id: dto.id,
    fullName: dto.fullName,
    email: dto.email,
    department: dto.department,
    createdAt: dto.createdAt,
  };
}

function mapTemplate(dto) {
  return {
    id: dto.id,
    code: dto.code,
    title: dto.title,
    description: dto.description || '',
    author: dto.authorName || '',
    status: dto.status,
    isSystem: dto.isSystem ?? false,
    currentVersionId: dto.currentVersionId,
    versionIds: dto.currentVersionId ? [dto.currentVersionId] : [],
    createdAt: dto.createdAt,
    updatedAt: dto.updatedAt,
  };
}

function mapVersion(dto) {
  return {
    id: dto.id,
    templateId: dto.templateId,
    number: dto.versionNumber,
    status: dto.status,
    changeComment: dto.changeComment,
    createdAt: dto.createdAt,
    createdBy: dto.createdBy,
    parentVersionId: dto.parentVersionId ?? null,
    finalControlType: dto.finalControlType ?? null,
    sheets: [],
  };
}

function mapStatement(dto, versionById, offeringById) {
  const version = versionById.get(dto.templateVersionId);
  const offering = offeringById?.get(dto.disciplineOfferingId);
  const autoTitle = offering
    ? `Ведомость ${offering.title} ${offering.academicYear}`
    : `Ведомость #${dto.id}`;
  return {
    id: dto.id,
    title: dto.title || autoTitle,
    offeringId: dto.disciplineOfferingId,
    versionId: dto.templateVersionId,
    templateId: version?.templateId ?? null,
    providerType: 'GOOGLE_SHEETS',
    status: dto.status,
    generationMode: dto.generationMode,
    createdAt: dto.createdAt,
    updatedAt: dto.updatedAt,
    createdBy: dto.createdBy,
  };
}

function mapExportJob(dto) {
  return {
    id: dto.id,
    statementId: dto.statementInstanceId,
    providerType: dto.providerType,
    status: dto.status,
    attemptCount: dto.attemptCount,
    errorMessage: dto.errorMessage,
    requestedAt: dto.requestedAt,
    startedAt: dto.startedAt,
    finishedAt: dto.finishedAt,
    requestedBy: dto.requestedBy,
    externalDocumentId: dto.externalDocumentId || null,
    externalUrl: dto.externalUrl || null,
  };
}

export const mappers = {
  student: mapStudent,
  group: mapGroup,
  offering: mapOffering,
  teacher: mapTeacher,
  template: mapTemplate,
  version: mapVersion,
  statement: mapStatement,
  exportJob: mapExportJob,
};

const EMPTY_DATA = {
  students: [],
  groups: [],
  offerings: [],
  teachers: [],
  templates: [],
  versions: [],
  statements: [],
  exports: [],
};

export function useCoreData() {
  const { api } = useAuth();
  const [data, setData] = React.useState(EMPTY_DATA);
  const [loading, setLoading] = React.useState(true);
  const [error, setError] = React.useState(null);
  const apiRef = React.useRef(api);
  apiRef.current = api;
  const inFlightRef = React.useRef(false);

  const load = React.useCallback(async () => {
    if (inFlightRef.current) return;
    inFlightRef.current = true;
    setLoading(true);
    setError(null);
    try {
      const _api = apiRef.current;
      const [
        studentsRaw,
        groupsRaw,
        offeringsRaw,
        teachersRaw,
        templatesRaw,
        statementsRaw,
        exportsRaw,
      ] = await Promise.all([
        _api.core.students.list(),
        _api.core.groups.list(),
        _api.core.offerings.list(),
        _api.core.teachers.list(),
        _api.core.templates.list(),
        _api.core.statements.list().catch(() => []),
        _api.core.exportJobs.list().catch(() => []),
      ]);
      const templates = (templatesRaw || []).map(mapTemplate);
      const allVersionsRaw = await _api.core.templateVersions.listAll().catch(() => []);
      const allVersions = (allVersionsRaw || []).map(mapVersion);
      const versionsByTemplateId = {};
      allVersions.forEach((v) => {
        if (!versionsByTemplateId[v.templateId]) versionsByTemplateId[v.templateId] = [];
        versionsByTemplateId[v.templateId].push(v.id);
      });
      templates.forEach((t) => { t.versionIds = versionsByTemplateId[t.id] || []; });

      const versionById = new Map(allVersions.map((v) => [v.id, v]));
      const offeringById = new Map((offeringsRaw || []).map((o) => [o.id, o]));
      const statements = (statementsRaw || []).map((s) => mapStatement(s, versionById, offeringById));
      const exportJobs = (exportsRaw || []).map(mapExportJob);

      setData({
        students: (studentsRaw || []).map(mapStudent),
        groups: (groupsRaw || []).map(mapGroup),
        offerings: (offeringsRaw || []).map(mapOffering),
        teachers: (teachersRaw || []).map(mapTeacher),
        templates,
        versions: allVersions,
        statements,
        exports: exportJobs,
      });
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
      inFlightRef.current = false;
    }
  }, []);

  React.useEffect(() => {
    load();
  }, [load]);

  return { data, loading, error, refetch: load };
}

export function usePrototype() {
  const { data, loading, error, refetch } = useCoreData();
  const [local, setLocal] = React.useState(null);

  React.useEffect(() => {
    if (!loading && !error) setLocal(null);
  }, [data, loading, error]);

  const effective = local ?? data;

  const save = React.useCallback((updater) => {
    setLocal((current) => {
      const base = current ?? data;
      return typeof updater === 'function' ? updater(base) : updater;
    });
  }, [data]);

  const reset = React.useCallback(() => {
    setLocal(null);
    refetch();
  }, [refetch]);

  return { data: effective, save, reset, loading, error, refetch };
}

export function useLocalDraft(initial) {
  const [data, setData] = React.useState(initial);
  const save = React.useCallback((updater) => {
    setData((current) =>
      typeof updater === 'function' ? updater(current) : updater,
    );
  }, []);
  const reset = React.useCallback(() => setData(initial), [initial]);
  return { data, save, reset, setData };
}

function useQuery(fetcher, key) {
  const [state, setState] = React.useState({ data: null, loading: true, error: null });

  React.useEffect(() => {
    let cancelled = false;
    setState((s) => ({ ...s, loading: true, error: null }));
    fetcher()
      .then((data) => { if (!cancelled) setState({ data, loading: false, error: null }); })
      .catch((err) => { if (!cancelled) setState({ data: null, loading: false, error: err }); });
    return () => { cancelled = true; };
  }, [key]);

  const refetch = React.useCallback(() => {
    setState((s) => ({ ...s, loading: true, error: null }));
    fetcher()
      .then((data) => setState({ data, loading: false, error: null }))
      .catch((err) => setState({ data: null, loading: false, error: err }));
  }, [key]);

  return { ...state, refetch };
}

export function useStudents(params) {
  const { api } = useAuth();
  const key = JSON.stringify(params);
  return useQuery(() => api.core.students.listPaged(params), key);
}

export function useStudentStats() {
  const { api } = useAuth();
  return useQuery(() => api.core.students.stats(), 'student-stats');
}

export function useGroups(params) {
  const { api } = useAuth();
  const key = JSON.stringify({ _type: 'groups', ...params });
  return useQuery(() => api.core.groups.listPaged(params), key);
}

export function useGroupStats() {
  const { api } = useAuth();
  return useQuery(() => api.core.groups.stats(), 'group-stats');
}

export function useGroup(id) {
  const { api } = useAuth();
  const key = `group-${id}`;
  return useQuery(() => api.core.groups.get(id), key);
}

export function useGroupMembers(groupId, params) {
  const { api } = useAuth();
  const key = JSON.stringify({ _type: 'group-members', groupId, ...params });
  return useQuery(() => api.core.groups.listMembers(groupId, params), key);
}

export function useTeachers() {
  const { api } = useAuth();
  return useQuery(() => api.core.teachers.list(), 'teachers');
}
