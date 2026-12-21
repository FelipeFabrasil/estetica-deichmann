// Default: same-origin (/api → Spring via next.config rewrite). Works for local + Cloudflare tunnel.
// Override with an absolute URL only when calling the API host directly.
const API_URL = process.env.NEXT_PUBLIC_API_URL ?? "";

export type ApiError = {
  message: string;
  status?: number;
  fields?: Record<string, string>;
};

function getToken(): string | null {
  if (typeof window === "undefined") return null;
  return localStorage.getItem("ed_token");
}

export function setToken(token: string | null) {
  if (typeof window === "undefined") return;
  if (token) localStorage.setItem("ed_token", token);
  else localStorage.removeItem("ed_token");
}

export async function api<T>(
  path: string,
  options: RequestInit = {},
): Promise<T> {
  const headers = new Headers(options.headers || {});
  if (!headers.has("Content-Type") && options.body) {
    headers.set("Content-Type", "application/json");
  }
  const token = getToken();
  if (token) headers.set("Authorization", `Bearer ${token}`);

  const res = await fetch(`${API_URL}${path}`, { ...options, headers });
  const isPublicAuth =
    path.startsWith("/api/auth/login") ||
    path.startsWith("/api/auth/status") ||
    path.startsWith("/api/auth/setup-password") ||
    path.startsWith("/api/auth/forgot-password") ||
    path.startsWith("/api/auth/reset-password");
  if (res.status === 401 && !isPublicAuth) {
    setToken(null);
    if (typeof window !== "undefined" && !window.location.pathname.startsWith("/login")) {
      window.location.href = "/login";
    }
    throw { message: "Sessão expirada", status: 401 } satisfies ApiError;
  }

  if (!res.ok) {
    let body: { message?: string; fields?: Record<string, string> } = {};
    try {
      body = await res.json();
    } catch {
      /* ignore */
    }
    throw {
      message: body.message || `Erro ${res.status}`,
      status: res.status,
      fields: body.fields,
    } satisfies ApiError;
  }

  if (res.status === 204) return undefined as T;
  return res.json() as Promise<T>;
}

export { API_URL };
