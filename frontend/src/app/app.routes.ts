import { Routes } from '@angular/router';

import { authGuard, guestGuard } from './core/auth/auth-guards';

export const routes: Routes = [
  {
    path: 'entrar',
    title: 'Entrar · LocaFácil',
    canMatch: [guestGuard],
    loadComponent: () => import('./features/auth/login').then((m) => m.Login),
  },
  {
    path: 'criar-conta',
    title: 'Criar conta · LocaFácil',
    canMatch: [guestGuard],
    loadComponent: () => import('./features/auth/signup').then((m) => m.Signup),
  },
  {
    path: '',
    canMatch: [authGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      {
        path: '',
        title: 'Início · LocaFácil',
        loadComponent: () => import('./features/home/home').then((m) => m.Home),
      },
      {
        path: 'imoveis',
        title: 'Imóveis · LocaFácil',
        loadComponent: () =>
          import('./features/properties/property-list').then((m) => m.PropertyList),
      },
      {
        path: 'imoveis/novo',
        title: 'Cadastrar imóvel · LocaFácil',
        loadComponent: () =>
          import('./features/properties/property-form').then((m) => m.PropertyForm),
      },
      {
        path: 'imoveis/:id',
        title: 'Editar imóvel · LocaFácil',
        loadComponent: () =>
          import('./features/properties/property-form').then((m) => m.PropertyForm),
      },
      {
        path: 'perfil',
        title: 'Meus dados · LocaFácil',
        loadComponent: () => import('./features/profile/profile').then((m) => m.Profile),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
