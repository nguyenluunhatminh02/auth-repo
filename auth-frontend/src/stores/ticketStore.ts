import { create } from 'zustand';
import type {
  EventResponse,
  SeatMapResponse,
  SeatInfo,
  ReservationResponse,
  QueuePositionResponse,
  SeatUpdateMessage,
} from '@/types/ticket.types';

interface TicketState {
  // Events
  events: EventResponse[];
  currentEvent: EventResponse | null;
  eventsLoading: boolean;

  // Seat map
  seatMap: SeatMapResponse | null;
  selectedSeats: SeatInfo[];
  seatMapLoading: boolean;

  // Reservation
  activeReservation: ReservationResponse | null;
  myReservations: ReservationResponse[];

  // Queue
  queuePosition: QueuePositionResponse | null;

  // Countdown
  countdownSeconds: number;
}

interface TicketActions {
  setEvents: (events: EventResponse[]) => void;
  setCurrentEvent: (event: EventResponse | null) => void;
  setEventsLoading: (loading: boolean) => void;

  setSeatMap: (seatMap: SeatMapResponse | null) => void;
  setSeatMapLoading: (loading: boolean) => void;
  toggleSeatSelection: (seat: SeatInfo) => void;
  clearSelectedSeats: () => void;

  setActiveReservation: (reservation: ReservationResponse | null) => void;
  setMyReservations: (reservations: ReservationResponse[]) => void;

  setQueuePosition: (position: QueuePositionResponse | null) => void;

  setCountdownSeconds: (seconds: number) => void;
  decrementCountdown: () => void;

  // WebSocket seat update handler
  applySeatUpdate: (update: SeatUpdateMessage) => void;

  reset: () => void;
}

type TicketStore = TicketState & TicketActions;

const initialState: TicketState = {
  events: [],
  currentEvent: null,
  eventsLoading: false,
  seatMap: null,
  selectedSeats: [],
  seatMapLoading: false,
  activeReservation: null,
  myReservations: [],
  queuePosition: null,
  countdownSeconds: 0,
};

export const useTicketStore = create<TicketStore>()((set, get) => ({
  ...initialState,

  setEvents: (events) => set({ events }),
  setCurrentEvent: (event) => set({ currentEvent: event }),
  setEventsLoading: (loading) => set({ eventsLoading: loading }),

  setSeatMap: (seatMap) => set({ seatMap }),
  setSeatMapLoading: (loading) => set({ seatMapLoading: loading }),

  toggleSeatSelection: (seat) => {
    const { selectedSeats } = get();
    const exists = selectedSeats.find((s) => s.id === seat.id);
    if (exists) {
      set({ selectedSeats: selectedSeats.filter((s) => s.id !== seat.id) });
    } else {
      // Max 6 seats
      if (selectedSeats.length >= 6) return;
      set({ selectedSeats: [...selectedSeats, seat] });
    }
  },
  clearSelectedSeats: () => set({ selectedSeats: [] }),

  setActiveReservation: (reservation) => set({ activeReservation: reservation }),
  setMyReservations: (reservations) => set({ myReservations: reservations }),

  setQueuePosition: (position) => set({ queuePosition: position }),

  setCountdownSeconds: (seconds) => set({ countdownSeconds: seconds }),
  decrementCountdown: () =>
    set((state) => ({
      countdownSeconds: Math.max(0, state.countdownSeconds - 1),
    })),

  applySeatUpdate: (update) => {
    const { seatMap } = get();
    if (!seatMap || seatMap.eventId !== update.eventId) return;

    const updatedSections = seatMap.sections.map((section) => ({
      ...section,
      seats: section.seats.map((seat) =>
        update.seatIds.includes(seat.id) ? { ...seat, status: update.status } : seat
      ),
      availableCount: section.seats.filter(
        (s) =>
          (update.seatIds.includes(s.id) ? update.status === 'AVAILABLE' : s.status === 'AVAILABLE')
      ).length,
    }));

    set({
      seatMap: {
        ...seatMap,
        sections: updatedSections,
        totalAvailable: update.availableCount,
      },
    });
  },

  reset: () => set(initialState),
}));
