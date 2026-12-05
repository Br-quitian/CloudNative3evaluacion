import { manager } from "../config/oidc";
export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message);
  }
}
export type Service = "transactions" | "kafka" | "rabbit";
const bases = {
  transactions: "/api",
  kafka: "/kafka-api/api/admin/kafka",
  rabbit: "/rabbit-api/api/admin/rabbit",
};
export async function api<T>(
  service: Service,
  path: string,
  options: RequestInit = {},
): Promise<T> {
  if (!path.startsWith("/") || path.includes("..") || path.includes("\\"))
    throw new Error("Ruta inválida");
  const user = await manager?.getUser();
  if (!user || user.expired)
    throw new ApiError(401, "La sesión venció. Vuelve a iniciar sesión.");
  const headers = new Headers(options.headers);
  headers.set("Authorization", `Bearer ${user.access_token}`);
  headers.set("Accept", "application/json");
  if (options.body) headers.set("Content-Type", "application/json");
  const signal = options.signal
    ? AbortSignal.any([options.signal, AbortSignal.timeout(25000)])
    : AbortSignal.timeout(25000);
  let response: Response;
  try {
    response = await fetch(bases[service] + path, {
      ...options,
      headers,
      signal,
      credentials: "omit",
      cache: "no-store",
      redirect: "error",
    });
  } catch (e) {
    if (options.signal?.aborted) throw e;
    throw new ApiError(
      0,
      "No se confirmó la respuesta. Actualiza el estado antes de repetir la operación.",
    );
  }
  const data =
    response.status === 204
      ? undefined
      : await response.json().catch(() => undefined);
  if (!response.ok) {
    if (response.status === 401)
      window.dispatchEvent(new Event("session-expired"));
    throw new ApiError(
      response.status,
      response.status === 403
        ? "Tu cuenta no tiene permiso para esta operación."
        : (data?.detail ?? `Solicitud rechazada (${response.status})`),
    );
  }
  return data as T;
}
export const errorText = (e: unknown) =>
  e instanceof Error ? e.message : "Error inesperado";
export interface Transaction {
  id: string;
  usuario: string;
  monto: string;
  origen: string;
  createdAt: string;
  status: string;
  kafkaPublished: boolean;
  rabbitPublished: boolean;
  kafkaConsumed: boolean;
  rabbitConsumed: boolean;
  attempts: number;
  lastError: string | null;
}
export interface Page {
  items: Transaction[];
  page: number;
  hasNext: boolean;
  total: number;
}
