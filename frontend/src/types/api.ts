// Types aligned with openapi.yaml and docs/spec/api-contract.md

export interface ServiceResponse {
  id: number;
  name: string;
  description: string | null;
  timezone: string;
}

export interface SlotResponse {
  id: number;
  date: string; // YYYY-MM-DD
  startTime: string; // HH:mm
  endTime: string; // HH:mm
}

export interface SlotDetailResponse {
  id: number;
  serviceId: number;
  serviceName: string;
  timezone: string;
  date: string; // YYYY-MM-DD
  startTime: string; // HH:mm
  endTime: string; // HH:mm
}

export interface BookingCreateRequest {
  slotId: number;
  name: string;
  email: string;
}

export type BookingStatus = 'CONFIRMED' | 'CANCELLED';

export interface BookingCreatedResponse {
  bookingId: number;
  confirmationCode: string;
  status: 'CONFIRMED';
  serviceName?: string;
  date?: string; // YYYY-MM-DD
  startTime?: string; // HH:mm
  endTime?: string; // HH:mm
}

export interface BookingCodeRequest {
  confirmationCode: string;
}

export interface BookingDetailsResponse {
  status: BookingStatus;
  serviceName: string;
  date: string; // YYYY-MM-DD
  startTime: string; // HH:mm
  endTime: string; // HH:mm
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  username: string;
}

export interface AdminServiceResponse {
  id: number;
  name: string;
  description: string | null;
  timezone: string;
  active: boolean;
}

export interface ServiceCreateRequest {
  name: string;
  description?: string | null;
  timezone: string;
}

export interface ServicePatchRequest {
  name?: string;
  description?: string | null;
  timezone?: string;
  active?: boolean;
}

export type AdminSlotBookingStatus = 'FREE' | 'CONFIRMED' | 'CANCELLED_HISTORY';

export interface AdminSlotResponse {
  id: number;
  serviceId: number;
  date: string; // YYYY-MM-DD
  startTime: string; // HH:mm
  endTime: string; // HH:mm
  active: boolean;
  bookingStatus: AdminSlotBookingStatus;
}

export interface SlotCreateRequest {
  serviceId: number;
  date: string; // YYYY-MM-DD
  startTime: string; // HH:mm
  endTime: string; // HH:mm
}

export interface SlotPatchRequest {
  date?: string; // YYYY-MM-DD
  startTime?: string; // HH:mm
  endTime?: string; // HH:mm
  active?: boolean;
}

export interface FieldError {
  field: string;
  message: string;
}

export type ApiErrorCode =
  | 'VALIDATION_ERROR'
  | 'SERVICE_NOT_FOUND'
  | 'SLOT_NOT_FOUND'
  | 'SLOT_ALREADY_BOOKED'
  | 'SLOT_INACTIVE'
  | 'SLOT_IN_PAST'
  | 'SLOT_OVERLAP'
  | 'BOOKING_NOT_FOUND'
  | 'BOOKING_ALREADY_CANCELLED'
  | 'CANCELLATION_DEADLINE_PASSED'
  | 'RESOURCE_CONFLICT'
  | 'RATE_LIMIT_EXCEEDED'
  | 'RESOURCE_NOT_FOUND'
  | 'METHOD_NOT_ALLOWED'
  | 'PAYLOAD_TOO_LARGE'
  | 'SERVICE_UNAVAILABLE'
  | 'NETWORK_ERROR'
  | 'UNKNOWN_ERROR'
  | (string & {});

export interface ProblemDetail {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  instance?: string;
  code?: ApiErrorCode;
  errors?: FieldError[];
}
