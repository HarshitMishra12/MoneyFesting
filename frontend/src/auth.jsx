import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api, session, setUnauthorizedHandler } from './api'

const AuthContext = createContext(null)
export const useAuth = () => useContext(AuthContext)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => (session.token() ? session.user() : null))

  const logout = useCallback(() => {
    session.clear()
    setUser(null)
  }, [])

  useEffect(() => { setUnauthorizedHandler(logout) }, [logout])

  const finish = (res) => {
    const u = { id: res.id, name: res.name, email: res.email }
    session.save(res.token, u)
    setUser(u)
  }

  const value = useMemo(() => ({
    user,
    login: async (email, password) => finish(await api('/api/auth/login', { method: 'POST', body: { email, password } })),
    signup: async (name, email, password) => finish(await api('/api/auth/signup', { method: 'POST', body: { name, email, password } })),
    logout,
  }), [user, logout])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
