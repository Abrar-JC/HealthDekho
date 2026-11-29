import { createContext, useContext, useState } from 'react';
import api from '../api/axiosClient';

// React Context = a way to share data (the logged-in user) with all pages without passing props.
const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  // Read the saved user once, so a page refresh keeps you logged in.
  const [user, setUser] = useState(() => {
    const saved = localStorage.getItem('user');
    return saved ? JSON.parse(saved) : null;
  });

  async function login(email, password) {
    const response = await api.post('/auth/login', { email, password });
    const { token, name, role } = response.data;

    const loggedInUser = { name, email: response.data.email, role };
    localStorage.setItem('token', token);
    localStorage.setItem('user', JSON.stringify(loggedInUser));
    setUser(loggedInUser);
    return loggedInUser;
  }

  function logout() {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    setUser(null);
  }

  const value = {
    user,
    isAdmin: user?.role === 'ADMIN',
    login,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// Custom hook: any component can call useAuth() to get the user, login and logout.
export function useAuth() {
  return useContext(AuthContext);
}
