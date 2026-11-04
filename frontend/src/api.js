
const API_BASE_URL = "http://localhost:8080/api";

export async function apiRequest(
  path,
  { method = "GET", token, body } = {}
) {
  const headers = {
    Accept: "application/json",
  };

  if (body !== undefined) {
    headers["Content-Type"] = "application/json";
  }

  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    method,
    headers,
    ...(body !== undefined ? { body: JSON.stringify(body) } : {}),
  });

  const text = await response.text();
  let data = null;

  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = { message: text };
    }
  }

  if (!response.ok) {
    throw new Error(
      data?.error ||
        data?.message ||
        `Request failed with HTTP ${response.status}`
    );
  }

  return data;
}

// Register a new user
export function registerUser(details) {
  return apiRequest("/auth/register", {
    method: "POST",
    body: details,
  });
}

// Log in a user
export function loginUser(credentials) {
  return apiRequest("/auth/login", {
    method: "POST",
    body: credentials,
  });
}

// Get the authenticated customer's repair requests
export function getMyRepairs(token) {
  return apiRequest("/repairs", { token });
}

// Get status history for a repair request
export function getRepairHistory(repairId, token) {
  return apiRequest(`/repairs/${repairId}/history`, {
    method: "GET",
    token,
  });
}

// Create a new repair request
export function createRepair(token, repair) {
  return apiRequest("/repairs", {
    method: "POST",
    token,
    body: repair,
  });
}

// Update a repair's status (staff/admin)
export function updateRepairStatus(token, repairId, status) {
  return apiRequest(`/repairs/${repairId}/status`, {
    method: "PATCH",
    token,
    body: { status },
  });
}

// Get the list of technicians (staff/admin)
export function getTechnicians(token) {
  return apiRequest("/repairs/technicians", { token });
}

// Assign a technician to a repair request (staff/admin)
export function assignTechnician(token, repairId, technicianId) {
  return apiRequest(`/repairs/${repairId}/technician`, {
    method: "PATCH",
    token,
    body: { technicianId },
  });
}

// Update repair cost and expected completion date (staff/admin)
export function updateRepairEstimate(
  token,
  repairId,
  estimatedCost,
  estimatedCompletionDate
) {
  return apiRequest(`/repairs/${repairId}/estimate`, {
    method: "PATCH",
    token,
    body: {
      estimatedCost: String(estimatedCost),
      estimatedCompletionDate,
    },
  });
}
