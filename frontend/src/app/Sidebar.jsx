import React from 'react';
import { NavLink } from 'react-router-dom';
import { Icon } from '../shared/icons';
import { usePrototype } from '../shared/store';

const navGroups = [
  {
    title: 'Обзор',
    items: [
      { to: '/', label: 'Панель', icon: 'dashboard', end: true },
    ],
  },
  {
    title: 'Справочники',
    items: [
      { to: '/academic/offerings', label: 'Дисциплины', icon: 'book' },
      { to: '/academic/groups', label: 'Группы', icon: 'users' },
      { to: '/academic/students', label: 'Студенты', icon: 'graduationCap' },
      { to: '/academic/teachers', label: 'Преподаватели', icon: 'user' },
      { to: '/templates', label: 'Шаблоны', icon: 'layers' },
    ],
  },
  {
    title: 'Ведомости',
    items: [
      { to: '/statements', label: 'Ведомости', icon: 'statements' },
      { to: '/statements/generate', label: 'Собрать', icon: 'wand' },
      { to: '/exports', label: 'Экспорт', icon: 'export' },
    ],
  },
];

function countFor() {
  return null;
}

export function Sidebar() {
  const { data } = usePrototype();
  return (
    <aside className="sidebar">
      <div className="brand">
        <div className="brand-mark">ES</div>
        <div className="brand-name">
          <strong>EduSheets</strong>
          <span>Конструктор ведомостей</span>
        </div>
      </div>

      <nav className="side-nav">
        {navGroups.map((group) => (
          <section key={group.title}>
            <h3>{group.title}</h3>
            {group.items.map((item) => {
              const count = countFor(item.to, data);
              return (
                <NavLink key={item.to} to={item.to} end={item.end}>
                  <span className="nav-icon"><Icon name={item.icon} size={18} /></span>
                  <span className="nav-label">{item.label}</span>
                  {count !== null && count !== undefined && count > 0 && (
                    <span className="nav-count">{count}</span>
                  )}
                </NavLink>
              );
            })}
          </section>
        ))}
      </nav>

      <div className="sidebar-footer">
        <div className="hint-card">
          <strong>Подсказка</strong>
          Сначала опишите дисциплину, затем проверьте группы и студентов, настройте шаблон и сгенерируйте ведомость.
        </div>
      </div>
    </aside>
  );
}
