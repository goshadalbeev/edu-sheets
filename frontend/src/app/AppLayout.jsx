import React from 'react';
import { Link, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from './AuthProvider';
import { Sidebar } from './Sidebar';
import { fullName, label } from '../shared/constants';
import { Avatar, Button, ToastStack } from '../shared/ui';
import { Icon } from '../shared/icons';

const breadcrumbMap = {
  '': 'Панель',
  academic: 'Справочник',
  students: 'Студенты',
  groups: 'Группы',
  offerings: 'Дисциплины',
  templates: 'Шаблоны',
  'template-versions': 'Версия шаблона',
  statements: 'Ведомости',
  generate: 'Генерация',
  exports: 'Экспорт',
  new: 'Новый',
};

function Breadcrumbs() {
  const location = useLocation();
  const raw = location.pathname.split('/').filter(Boolean);
  if (raw.length === 0) {
    return <span className="current">Панель</span>;
  }
  const items = [{ to: '/', label: 'Панель' }];
  let accumulated = '';
  let prevPart = '';
  raw.forEach((part) => {
    accumulated += `/${part}`;
    if (/^\d+$/.test(part) && ['template-versions', 'templates', 'statements'].includes(prevPart)) {
      prevPart = part;
      return;
    }
    const readable = breadcrumbMap[part] || (/^\d+$/.test(part) ? `#${part}` : part);
    items.push({ to: accumulated, label: readable });
    prevPart = part;
  });
  return (
    <div className="breadcrumbs">
      {items.map((item, index) => {
        const isLast = index === items.length - 1;
        return (
          <React.Fragment key={item.to}>
            {index > 0 && <Icon name="chevronRight" size={12} className="sep" />}
            {isLast ? (
              <span className="current">{item.label}</span>
            ) : (
              <Link to={item.to}>{item.label}</Link>
            )}
          </React.Fragment>
        );
      })}
    </div>
  );
}

export function AppLayout() {
  const { user, logout, toasts, removeToast } = useAuth();
  const location = useLocation();
  const isBuilder = location.pathname.startsWith('/template-versions/');

  return (
    <div className="app-shell">
      <Sidebar />

      <div className="app-body">
        <header className="topbar">
          <div className="left">
            <Breadcrumbs />
          </div>
          <div className="topbar-actions">
            <Button tone="ghost" size="sm" icon="logout" onClick={logout}>Выйти</Button>
            <div className="user-menu" role="button" tabIndex={0}>
              <Avatar name={fullName(user)} size={32} />
              <div className="user-info">
                <strong>{fullName(user)}</strong>
                <span>{label(user?.role, 'role')}</span>
              </div>
            </div>
          </div>
        </header>

        <main className={`content ${isBuilder ? 'builder' : ''}`}>
          <Outlet />
        </main>
      </div>
      <ToastStack toasts={toasts} onDismiss={removeToast} />
    </div>
  );
}
