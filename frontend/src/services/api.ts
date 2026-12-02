import {
  AdminServiceResponse,
  AdminSlotResponse,
  ApiErrorCode,
  BookingCodeRequest,
  BookingCreateRequest,
  BookingCreatedResponse,
  BookingDetailsResponse,
  FieldError,
  LoginRequest,
  LoginResponse,
  ProblemDetail,
  ServiceCreateRequest,
  ServicePatchRequest,
  ServiceResponse,
  SlotCreateRequest,
  SlotDetailResponse,
  SlotPatchRequest,
  SlotResponse,
} from '../types/api';

const rawBaseUrl = import.meta.env.VITE_API_BASE_URL;
export const API_BASE_URL =
  typeof rawBaseUrl === 'string' && rawBaseUrl.startsWith('/') && !rawBaseUrl.startsWith('//')
    ? rawBaseUrl.replace(/\/+$/, '') || '/api'
    : '/api';

const MUTATING_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

type UnauthorizedListener = () => void;
const unauthorizedListeners = new Set<UnauthorizedListener>();

export function subscribeUnauthorized(listener: UnauthorizedListener): () => void {
  unauthorizedListeners.add(listener);
  return () => {
    unauthorizedListeners.delete(listener);
  };
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: ApiErrorCode;
  readonly errors: FieldError[];
  readonly detail?: string;
  readonly userMessage: string;

  constructor(params: {
    status: number;
    code?: ApiErrorCode;
    errors?: FieldError[];
    detail?: string;
    message?: string;
  }) {
    const userMessage = params.message ?? mapApiErrorMessage(params.status, params.code);
    super(userMessage);
    this.name = 'ApiError';
    this.status = params.status;
    this.code = params.code ?? (params.status === 0 ? 'NETWORK_ERROR' : 'UNKNOWN_ERROR');
    this.errors = params.errors ?? [];
    this.detail = params.detail;
    this.userMessage = userMessage;
  }
}

export function isApiError(error: unknown): error is ApiError {
  return error instanceof ApiError;
}

export function mapApiErrorMessage(status: number, code?: string): string {
  switch (code) {
    case 'VALIDATION_ERROR':
      return 'Veuillez vérifier les informations saisies.';
    case 'SERVICE_NOT_FOUND':
      return 'Ce service est introuvable ou n’est plus disponible.';
    case 'SLOT_NOT_FOUND':
      return 'Ce créneau n’est plus disponible.';
    case 'SLOT_ALREADY_BOOKED':
      return 'Ce créneau vient d’être réservé. Veuillez en choisir un autre.';
    case 'SLOT_INACTIVE':
      return 'Ce créneau a été désactivé. Veuillez en choisir un autre.';
    case 'SLOT_IN_PAST':
      return 'Ce créneau est déjà passé. Veuillez en choisir un autre.';
    case 'SLOT_OVERLAP':
      return 'Ce créneau chevauche un créneau existant pour ce service.';
    case 'BOOKING_NOT_FOUND':
      return 'Aucune réservation trouvée pour ce code de confirmation.';
    case 'BOOKING_ALREADY_CANCELLED':
      return 'Ce rendez-vous a déjà été annulé.';
    case 'CANCELLATION_DEADLINE_PASSED':
      return 'Le délai d’annulation pour ce rendez-vous est dépassé.';
    case 'RESOURCE_CONFLICT':
      return 'Conflit avec une ressource existante.';
    case 'UNAUTHORIZED':
      return 'Authentification requise ou session expirée.';
    case 'RATE_LIMIT_EXCEEDED':
      return 'Trop de requêtes effectuées. Merci de patienter quelques instants avant de réessayer.';
    case 'PAYLOAD_TOO_LARGE':
      return 'La requête dépasse la taille maximale autorisée.';
    case 'SERVICE_UNAVAILABLE':
      return 'Le service est temporairement indisponible. Veuillez réessayer plus tard.';
    default:
      break;
  }

  switch (status) {
    case 0:
      return 'Le serveur est temporairement inaccessible. Vérifiez votre connexion et réessayez.';
    case 400:
      return 'Les données saisies sont invalides.';
    case 401:
      return 'Authentification requise ou session expirée.';
    case 403:
      return 'Action non autorisée ou jeton de sécurité expiré. Rechargez la page.';
    case 404:
      return 'L’élément demandé est introuvable.';
    case 409:
      return 'Conflit métier détecté. Veuillez actualiser les données.';
    case 429:
      return 'Trop de requêtes effectuées. Merci de patienter quelques instants avant de réessayer.';
    case 500:
    case 502:
    case 503:
    case 504:
      return 'Une erreur serveur est survenue. Veuillez réessayer plus tard.';
    default:
      return 'Une erreur inattendue est survenue. Veuillez réessayer.';
  }
}

export function getCookie(name: string): string | undefined {
  if (typeof document === 'undefined' || !document.cookie) {
    return undefined;
  }
  const prefix = `${encodeURIComponent(name)}=`;
  const parts = document.cookie.split(';');
  for (const part of parts) {
    const trimmed = part.trim();
    if (trimmed.startsWith(prefix)) {
      return decodeURIComponent(trimmed.slice(prefix.length));
    }
  }
  return undefined;
}

function isFieldError(value: unknown): value is FieldError {
  return (
    typeof value === 'object' &&
    value !== null &&
    typeof (value as FieldError).field === 'string' &&
    typeof (value as FieldError).message === 'string'
  );
}

async function parseProblemDetail(res: Response): Promise<ProblemDetail | null> {
  const contentType = res.headers.get('content-type') ?? '';
  if (!contentType.includes('json')) {
    return null;
  }
  try {
    const body: unknown = await res.json();
    if (typeof body !== 'object' || body === null) {
      return null;
    }
    const record = body as Record<string, unknown>;
    const errors = Array.isArray(record.errors) ? record.errors.filter(isFieldError) : undefined;
    return {
      type: typeof record.type === 'string' ? record.type : undefined,
      title: typeof record.title === 'string' ? record.title : undefined,
      status: typeof record.status === 'number' ? record.status : res.status,
      detail: typeof record.detail === 'string' ? record.detail : undefined,
      instance: typeof record.instance === 'string' ? record.instance : undefined,
      code: typeof record.code === 'string' ? record.code : undefined,
      errors,
    };
  } catch {
    return null;
  }
}

async function request<T>(
  path: string,
  options: RequestInit = {},
  config: { csrf?: boolean } = {}
): Promise<T> {
  const method = (options.method ?? 'GET').toUpperCase();
  const headers = new Headers(options.headers);

  if (!headers.has('Accept')) {
    headers.set('Accept', 'application/json');
  }
  if (options.body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (config.csrf && MUTATING_METHODS.has(method)) {
    const xsrfToken = getCookie('XSRF-TOKEN');
    if (xsrfToken) {
      headers.set('X-XSRF-TOKEN', xsrfToken);
    }
  }

  let res: Response;
  try {
    res = await fetch(`${API_BASE_URL}${path}`, {
      ...options,
      method,
      headers,
      credentials: 'same-origin',
    });
  } catch {
    throw new ApiError({
      status: 0,
      code: 'NETWORK_ERROR',
    });
  }

  if (!res.ok) {
    if (
      res.status === 401 &&
      path.startsWith('/admin/') &&
      path !== '/admin/me' &&
      path !== '/admin/login'
    ) {
      for (const listener of unauthorizedListeners) {
        listener();
      }
    }
    const problem = await parseProblemDetail(res);
    throw new ApiError({
      status: res.status,
      code: problem?.code,
      errors: problem?.errors,
      detail: problem?.detail,
    });
  }

  if (res.status === 204 || res.status === 205) {
    return undefined as T;
  }

  const text = await res.text();
  if (!text) {
    return undefined as T;
  }
  return JSON.parse(text) as T;
}

// =========================
// Public endpoints
// =========================

export function fetchPublicServices(): Promise<ServiceResponse[]> {
  return request<ServiceResponse[]>('/services');
}

export function fetchAvailableSlots(
  serviceId: number,
  date: string
): Promise<SlotResponse[]> {
  const params = new URLSearchParams({
    serviceId: String(serviceId),
    date,
  });
  return request<SlotResponse[]>(`/slots?${params.toString()}`);
}

export function fetchPublicSlotById(slotId: number): Promise<SlotDetailResponse> {
  return request<SlotDetailResponse>(`/slots/${encodeURIComponent(String(slotId))}`);
}

export function createBooking(
  payload: BookingCreateRequest
): Promise<BookingCreatedResponse> {
  return request<BookingCreatedResponse>('/bookings', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function lookupBooking(
  payload: BookingCodeRequest
): Promise<BookingDetailsResponse> {
  return request<BookingDetailsResponse>('/bookings/lookup', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function cancelBooking(payload: BookingCodeRequest): Promise<void> {
  return request<void>('/bookings/cancel', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

// =========================
// Admin endpoints (session cookie + X-XSRF-TOKEN)
// =========================

export function getAdminMe(): Promise<LoginResponse> {
  return request<LoginResponse>('/admin/me');
}

export function adminLogin(payload: LoginRequest): Promise<LoginResponse> {
  return request<LoginResponse>(
    '/admin/login',
    {
      method: 'POST',
      body: JSON.stringify(payload),
    },
    { csrf: true }
  );
}

export function adminLogout(): Promise<void> {
  return request<void>(
    '/admin/logout',
    {
      method: 'POST',
    },
    { csrf: true }
  );
}

export function fetchAdminServices(): Promise<AdminServiceResponse[]> {
  return request<AdminServiceResponse[]>('/admin/services');
}

export function fetchAdminServiceById(serviceId: number): Promise<AdminServiceResponse> {
  return request<AdminServiceResponse>(
    `/admin/services/${encodeURIComponent(String(serviceId))}`
  );
}

export function createAdminService(
  payload: ServiceCreateRequest
): Promise<AdminServiceResponse> {
  return request<AdminServiceResponse>(
    '/admin/services',
    {
      method: 'POST',
      body: JSON.stringify(payload),
    },
    { csrf: true }
  );
}

export function updateAdminService(
  serviceId: number,
  payload: ServicePatchRequest
): Promise<AdminServiceResponse> {
  return request<AdminServiceResponse>(
    `/admin/services/${encodeURIComponent(String(serviceId))}`,
    {
      method: 'PATCH',
      body: JSON.stringify(payload),
    },
    { csrf: true }
  );
}

export function fetchAdminServiceSlots(
  serviceId: number,
  date: string
): Promise<AdminSlotResponse[]> {
  const params = new URLSearchParams({ date });
  return request<AdminSlotResponse[]>(
    `/admin/services/${encodeURIComponent(String(serviceId))}/slots?${params.toString()}`
  );
}

export function fetchAdminSlotById(slotId: number): Promise<AdminSlotResponse> {
  return request<AdminSlotResponse>(
    `/admin/slots/${encodeURIComponent(String(slotId))}`
  );
}

export function createAdminSlot(
  payload: SlotCreateRequest
): Promise<AdminSlotResponse> {
  return request<AdminSlotResponse>(
    '/admin/slots',
    {
      method: 'POST',
      body: JSON.stringify(payload),
    },
    { csrf: true }
  );
}

export function updateAdminSlot(
  slotId: number,
  payload: SlotPatchRequest
): Promise<AdminSlotResponse> {
  return request<AdminSlotResponse>(
    `/admin/slots/${encodeURIComponent(String(slotId))}`,
    {
      method: 'PATCH',
      body: JSON.stringify(payload),
    },
    { csrf: true }
  );
}
