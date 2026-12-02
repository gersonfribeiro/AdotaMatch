/**
 * @description Configurações globais de comunicação com a API RESTful do backend.
 */
export const PUBLIC_DEMO = import.meta.env.VITE_PUBLIC_DEMO === 'true';
export const HOSTED_DEMO = import.meta.env.VITE_HOSTED_DEMO === 'true';

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1';

export const DEFAULT_REQUEST_TIMEOUT = 30000;
