// ── Enums ────────────────────────────────────────────────────────────

export type EventCategory = 'CONCERT' | 'SPORTS' | 'THEATER' | 'COMEDY' | 'FESTIVAL' | 'OTHER';
export type EventStatus = 'DRAFT' | 'PUBLISHED' | 'ON_SALE' | 'SOLD_OUT' | 'CANCELLED' | 'COMPLETED';
export type SeatStatus = 'AVAILABLE' | 'RESERVED' | 'SOLD' | 'BLOCKED';
export type ReservationStatus = 'PENDING' | 'CONFIRMED' | 'EXPIRED' | 'CANCELLED';
export type PaymentStatus = 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED' | 'REFUNDED';
export type QueueStatus = 'WAITING' | 'ACTIVE' | 'EXPIRED' | 'COMPLETED';

// ── Response DTOs ───────────────────────────────────────────────────

export interface VenueInfo {
  id: string;
  name: string;
  city: string;
  state: string;
  country: string;
  capacity: number;
  imageUrl?: string;
}

export interface TicketTier {
  id: string;
  name: string;
  description?: string;
  price: number;
  currency: string;
  totalQuantity: number;
  availableQuantity: number;
  maxPerUser?: number;
  sortOrder: number;
}

export interface EventResponse {
  id: string;
  name: string;
  description?: string;
  venue?: VenueInfo;
  artistName?: string;
  category: EventCategory;
  eventDate: string;
  doorsOpenAt?: string;
  status: EventStatus;
  coverImageUrl?: string;
  totalTickets: number;
  availableTickets: number;
  onSaleAt?: string;
  presaleAt?: string;
  maxTicketsPerUser?: number;
  queueEnabled?: boolean;
  ticketTiers?: TicketTier[];
  createdAt: string;
}

export interface SeatInfo {
  id: string;
  section: string;
  rowName: string;
  seatNumber: number;
  status: SeatStatus;
  price: number;
  tierName?: string;
  tierId?: string;
}

export interface SectionInfo {
  section: string;
  seats: SeatInfo[];
  availableCount: number;
}

export interface SeatMapResponse {
  eventId: string;
  sections: SectionInfo[];
  totalAvailable: number;
  totalSeats: number;
}

export interface ReservationItem {
  id: string;
  tierName?: string;
  price: number;
  seatLabel?: string;
  status: string;
}

export interface ReservationResponse {
  id: string;
  eventId: string;
  eventName: string;
  venueName?: string;
  eventDate: string;
  status: ReservationStatus;
  totalAmount: number;
  currency: string;
  ticketCount: number;
  expiresAt?: string;
  confirmedAt?: string;
  items: ReservationItem[];
  remainingSeconds?: number;
  createdAt: string;
}

export interface PaymentResponse {
  id: string;
  reservationId: string;
  amount: number;
  currency: string;
  status: PaymentStatus;
  clientSecret?: string;
  providerPaymentId?: string;
  createdAt: string;
  completedAt?: string;
}

export interface QueuePositionResponse {
  eventId: string;
  eventName: string;
  status: QueueStatus;
  position: number;
  aheadOfYou: number;
  totalInQueue: number;
  queueToken: string;
  estimatedWaitSeconds: number;
  joinedAt: string;
  activatedAt?: string;
  expiresAt?: string;
}

// ── Request DTOs ────────────────────────────────────────────────────

export interface ReserveTicketsRequest {
  eventId: string;
  tierId: string;
  seatIds?: string[];
  quantity?: number;
}

export interface InitiatePaymentRequest {
  reservationId: string;
}

// ── Admin Request DTOs ──────────────────────────────────────────────

export interface CreateEventRequest {
  name: string;
  description?: string;
  venueId: string;
  artistName?: string;
  category: EventCategory;
  eventDate: string;
  doorsOpenAt?: string;
  coverImageUrl?: string;
  totalTickets: number;
  maxTicketsPerUser?: number;
  onSaleAt?: string;
  presaleAt?: string;
  queueEnabled?: boolean;
}

export interface CreateTicketTierRequest {
  name: string;
  description?: string;
  price: number;
  currency?: string;
  totalQuantity: number;
  maxPerUser?: number;
  sortOrder?: number;
}

// ── Paginated response ──────────────────────────────────────────────

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  first: boolean;
  last: boolean;
}

// ── WebSocket messages ──────────────────────────────────────────────

export interface SeatUpdateMessage {
  eventId: string;
  seatIds: string[];
  status: SeatStatus;
  availableCount: number;
}

export interface QueueStatsMessage {
  eventId: string;
  totalInQueue: number;
  availableTickets: number;
}

export interface BookingStatusMessage {
  reservationId: string;
  status: string;
  message: string;
}
