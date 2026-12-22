import axios from "axios";

const API = axios.create({
  baseURL: "/api",
  headers: {
    "Content-Type": "application/json",
  },
});

API.interceptors.request.use((config) => {
  const token = sessionStorage.getItem("pulseops_access_token");

  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }

  return config;
});

API.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      sessionStorage.removeItem("pulseops_access_token");
      window.dispatchEvent(new Event("pulseops:unauthorized"));
    }

    return Promise.reject(error);
  },
);

export default API;
