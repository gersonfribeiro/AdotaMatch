// Ecossistema
import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';

// Views das Features
import RecommendationView from '@/features/recommendation/views/RecommendationView.vue';
import PetCatalogView from '@/features/pet/views/PetCatalogView.vue';
import ShelterDashboardView from '@/features/pet/views/ShelterDashboardView.vue';
import LoginView from '@/features/auth/views/LoginView.vue';
import RegisterView from '@/features/auth/views/RegisterView.vue';
import MyAdoptionsView from '@/features/adopter/views/MyAdoptionsView.vue';

// Configuração
import { PUBLIC_DEMO } from '@/shared/constants/C_API_CONFIG';
import { useAuthStore } from '@/features/auth/stores/useAuthStore';

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: '/match',
  },
  {
    path: '/match',
    name: 'recommendation-match',
    component: RecommendationView,
  },
  {
    path: '/pets',
    name: 'pet-catalog',
    component: PetCatalogView,
  },
  {
    path: '/shelter',
    name: 'shelter-dashboard',
    component: ShelterDashboardView,
  },
  {
    path: '/login',
    name: 'auth-login',
    component: LoginView,
  },
  {
    path: '/register',
    name: 'auth-register',
    component: RegisterView,
  },
  {
    path: '/my-adoptions',
    name: 'adopter-my-adoptions',
    component: MyAdoptionsView,
  },
];

export const router = createRouter({
  history: createWebHistory(),
  routes: PUBLIC_DEMO ? routes.filter((pRoute) => ['/', '/match', '/pets'].includes(pRoute.path)) : routes,
});

router.beforeEach((pTo) => {
  if (pTo.path !== '/shelter' && pTo.path !== '/my-adoptions') return;
  const auth = useAuthStore();
  if (!auth.isAuthenticated) return '/login';
  if (pTo.path === '/shelter' && !auth.isGuardian && !auth.isShelter) return '/match';
  if (pTo.path === '/my-adoptions' && !auth.isAdopter) return '/match';
});
