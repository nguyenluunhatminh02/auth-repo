import apiClient from './client';
import type {
  EventResponse,
  SeatMapResponse,
  TicketTier,
  ReservationResponse,
  PaymentResponse,
  QueuePositionResponse,
  ReserveTicketsRequest,
  InitiatePaymentRequest,
  CreateEventRequest,
  CreateTicketTierRequest,
  Page,
} from '@/types/ticket.types';

// ── Events API ──────────────────────────────────────────────────────

export const eventsApi = {
  list: (page = 0, size = 20) =>
    apiClient.get<Page<EventResponse>>('/events', { params: { page, size } }).then((r) => r.data),

  search: (query: string, page = 0, size = 20) =>
    apiClient.get<Page<EventResponse>>('/events/search', { params: { q: query, page, size } }).then((r) => r.data),

  getById: (eventId: string) =>
    apiClient.get<EventResponse>(`/events/${eventId}`).then((r) => r.data),

  getTiers: (eventId: string) =>
    apiClient.get<TicketTier[]>(`/events/${eventId}/tiers`).then((r) => r.data),

  getSeatMap: (eventId: string) =>
    apiClient.get<SeatMapResponse>(`/events/${eventId}/seats`).then((r) => r.data),

  // ── Admin endpoints ──
  create: (request: CreateEventRequest) =>
    apiClient.post<EventResponse>('/events', request).then((r) => r.data),

  addTier: (eventId: string, request: CreateTicketTierRequest) =>
    apiClient.post<TicketTier>(`/events/${eventId}/tiers`, request).then((r) => r.data),

  publish: (eventId: string) =>
    apiClient.post<EventResponse>(`/events/${eventId}/publish`).then((r) => r.data),

  openSales: (eventId: string) =>
    apiClient.post<EventResponse>(`/events/${eventId}/open-sales`).then((r) => r.data),
};

// ── Bookings API ────────────────────────────────────────────────────

export const bookingsApi = {
  reserve: (request: ReserveTicketsRequest) =>
    apiClient.post<ReservationResponse>('/bookings/reserve', request).then((r) => r.data),

  getAll: () =>
    apiClient.get<ReservationResponse[]>('/bookings').then((r) => r.data),

  getById: (reservationId: string) =>
    apiClient.get<ReservationResponse>(`/bookings/${reservationId}`).then((r) => r.data),

  cancel: (reservationId: string) =>
    apiClient.post<ReservationResponse>(`/bookings/${reservationId}/cancel`).then((r) => r.data),
};

// ── Payments API ────────────────────────────────────────────────────

export const paymentsApi = {
  initiate: (request: InitiatePaymentRequest) =>
    apiClient.post<PaymentResponse>('/payments/initiate', request).then((r) => r.data),

  getByReservation: (reservationId: string) =>
    apiClient.get<PaymentResponse>(`/payments/reservation/${reservationId}`).then((r) => r.data),
};

// ── Queue API ───────────────────────────────────────────────────────

export const queueApi = {
  join: (eventId: string) =>
    apiClient.post<QueuePositionResponse>(`/queue/join/${eventId}`).then((r) => r.data),

  getPosition: (eventId: string) =>
    apiClient.get<QueuePositionResponse>(`/queue/position/${eventId}`).then((r) => r.data),

  checkToken: (queueToken: string) =>
    apiClient.get<QueuePositionResponse>(`/queue/token/${queueToken}`).then((r) => r.data),
};
