import axios from 'axios';

// One Axios instance used by every page.
// Locally the base URL is "/api" (Vite forwards it to Spring Boot).
const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api',
});

// Before every request: attach the JWT token (if logged in).
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// After every response: if the token expired (401), log out and go to the login page.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLoginCall = error.config?.url?.includes('/auth/login');
    if (error.response?.status === 401 && !isLoginCall) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

// Turns any API error into a readable message for the user.
export function getErrorMessage(error) {
  if (error.response?.data?.message) {
    return error.response.data.message;
  }
  if (error.request && !error.response) {
    return 'Cannot reach the server. Please check that the backend is running.';
  }
  return 'Something went wrong. Please try again.';
}

// Field-level validation errors from the backend, e.g. { email: "must not be blank" }
export function getFieldErrors(error) {
  return error.response?.data?.fieldErrors || {};
}

export default api;
