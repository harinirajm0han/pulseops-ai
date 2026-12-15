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
  return response.data;
};

export const createIncident = async (incident) => {
  const response = await API.post("/incidents", incident);
  return response.data;
};

export default API;
