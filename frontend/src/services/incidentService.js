import axios from "axios";

const API = axios.create({
  baseURL: "/api",
  headers: {
    "Content-Type": "application/json",
  },
});

export const getIncidentAnalytics = async () => {
  const response = await API.get("/incidents/analytics");
  return response.data;
};

export const getAllIncidents = async () => {
  const response = await API.get("/incidents");
  if (!Array.isArray(response.data)) {
    throw new TypeError("Expected GET /api/incidents to return an array.");
  }
  return response.data;
};

export const createIncident = async (incident) => {
  const response = await API.post("/incidents", incident);
  return response.data;
};

export const getIncidentById = async (id) => {
  const response = await API.get(`/incidents/${id}`);
  return response.data;
};

export const getIncidentAnalysis = async (id) => {
  const response = await API.get(`/incidents/${id}/analysis`);
  return response.data;
};

export const updateIncident = async (id, incidentData) => {
  const response = await API.put(`/incidents/${id}`, incidentData);
  return response.data;
};

export const deleteIncident = async (id) => {
  await API.delete(`/incidents/${id}`);
};

export const getAllServices = async () => {
  const response = await API.get("/services");
  if (!Array.isArray(response.data)) {
    throw new TypeError("Expected GET /api/services to return an array.");
  }
  return response.data;
};

export const createMonitoredService = async (serviceData) => {
  const response = await API.post("/services", serviceData);
  return response.data;
};

export const getServiceHealth = async (id) => {
  const response = await API.get(`/services/${id}/health`);
  return response.data;
};

export const triggerHealthCheck = async (id) => {
  const response = await API.post(`/services/${id}/health-check`);
  return response.data;
};

export const getServiceHistory = async (id) => {
  const response = await API.get(`/services/${id}/history`);
  if (!Array.isArray(response.data)) {
    throw new TypeError(
      "Expected GET /api/services/{id}/history to return an array.",
    );
  }
  return response.data;
};

export default API;
