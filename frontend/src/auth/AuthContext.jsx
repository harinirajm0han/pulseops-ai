import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
} from "react";

import API from "../services/api";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  const logout = useCallback(() => {
    sessionStorage.removeItem("pulseops_access_token");
    setUser(null);
  }, []);

  useEffect(() => {
    const handleUnauthorized = () => {
      sessionStorage.removeItem("pulseops_access_token");
      setUser(null);
    };

    window.addEventListener("pulseops:unauthorized", handleUnauthorized);

    const token = sessionStorage.getItem("pulseops_access_token");

    if (!token) {
      setLoading(false);
    } else {
      API.get("/auth/me")
        .then((response) => setUser(response.data))
        .catch(() => {
          sessionStorage.removeItem("pulseops_access_token");
          setUser(null);
        })
        .finally(() => setLoading(false));
    }

    return () => {
      window.removeEventListener("pulseops:unauthorized", handleUnauthorized);
    };
  }, []);

  const login = async (email, password) => {
    const response = await API.post("/auth/login", { email, password });
    sessionStorage.setItem("pulseops_access_token", response.data.accessToken);
    setUser(response.data.user);
    return response.data.user;
  };

  const register = async (username, email, password) => {
    const response = await API.post("/auth/register", {
      username,
      email,
      password,
    });
    sessionStorage.setItem("pulseops_access_token", response.data.accessToken);
    setUser(response.data.user);
    return response.data.user;
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        login,
        register,
        logout,
        isAdmin: user?.role === "ADMIN",
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error("useAuth must be used inside AuthProvider");
  }

  return context;
}
