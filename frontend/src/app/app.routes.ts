import { Routes } from '@angular/router';

import { authGuard, guestGuard, visitorGuard } from './core/auth/auth-guards';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'zéAluguel · Gestão de aluguéis para o pequeno locador',
    canMatch: [visitorGuard],
    loadComponent: () => import('./features/landing/landing').then((m) => m.Landing),
  },
  {
    path: 'entrar',
    title: 'Entrar · zéAluguel',
    canMatch: [guestGuard],
    loadComponent: () => import('./features/auth/login').then((m) => m.Login),
  },
  // Sem guarda: abrem com ou sem sessão (spec 010).
  {
    path: 'esqueci-senha',
    title: 'Esqueci minha senha · zéAluguel',
    loadComponent: () => import('./features/auth/forgot-password').then((m) => m.ForgotPassword),
  },
  {
    path: 'redefinir-senha',
    title: 'Criar nova senha · zéAluguel',
    loadComponent: () => import('./features/auth/reset-password').then((m) => m.ResetPassword),
  },
  // Textos legais: públicos, com ou sem sessão (spec 012).
  {
    path: 'termos',
    title: 'Termos de uso · zéAluguel',
    loadComponent: () => import('./features/legal/terms-page').then((m) => m.TermsPage),
  },
  {
    path: 'privacidade',
    title: 'Política de privacidade · zéAluguel',
    loadComponent: () => import('./features/legal/privacy-page').then((m) => m.PrivacyPage),
  },
  {
    path: 'criar-conta',
    title: 'Criar conta · zéAluguel',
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
        title: 'Início · zéAluguel',
        loadComponent: () => import('./features/home/home').then((m) => m.Home),
      },
      {
        path: 'imoveis',
        title: 'Imóveis · zéAluguel',
        loadComponent: () =>
          import('./features/properties/property-list').then((m) => m.PropertyList),
      },
      {
        path: 'imoveis/novo',
        title: 'Cadastrar imóvel · zéAluguel',
        loadComponent: () =>
          import('./features/properties/property-form').then((m) => m.PropertyForm),
      },
      {
        path: 'imoveis/:id',
        title: 'Editar imóvel · zéAluguel',
        loadComponent: () =>
          import('./features/properties/property-form').then((m) => m.PropertyForm),
      },
      {
        path: 'inquilinos',
        title: 'Inquilinos · zéAluguel',
        loadComponent: () => import('./features/tenants/tenant-list').then((m) => m.TenantList),
      },
      {
        path: 'inquilinos/novo',
        title: 'Cadastrar inquilino · zéAluguel',
        loadComponent: () => import('./features/tenants/tenant-form').then((m) => m.TenantForm),
      },
      {
        path: 'inquilinos/:id',
        title: 'Editar inquilino · zéAluguel',
        loadComponent: () => import('./features/tenants/tenant-form').then((m) => m.TenantForm),
      },
      {
        path: 'contratos',
        title: 'Contratos · zéAluguel',
        loadComponent: () => import('./features/leases/lease-list').then((m) => m.LeaseList),
      },
      {
        path: 'contratos/novo',
        title: 'Cadastrar contrato · zéAluguel',
        loadComponent: () => import('./features/leases/lease-form').then((m) => m.LeaseForm),
      },
      {
        path: 'contratos/:id/parcelas',
        title: 'Parcelas · zéAluguel',
        loadComponent: () => import('./features/charges/lease-charges').then((m) => m.LeaseCharges),
      },
      {
        path: 'contratos/:id',
        title: 'Editar contrato · zéAluguel',
        loadComponent: () => import('./features/leases/lease-form').then((m) => m.LeaseForm),
      },
      {
        path: 'perfil',
        title: 'Meus dados · zéAluguel',
        loadComponent: () => import('./features/profile/profile').then((m) => m.Profile),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
