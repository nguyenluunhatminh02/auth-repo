import { useEffect, useRef, useCallback } from 'react';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { useTicketStore } from '@/stores/ticketStore';
import type { SeatUpdateMessage, QueuePositionResponse, BookingStatusMessage } from '@/types/ticket.types';

const WS_URL = import.meta.env.VITE_WS_URL || 'http://localhost:8080/ws/tickets';

interface UseTicketWebSocketOptions {
  eventId?: string;
  userId?: string;
  onQueueUpdate?: (position: QueuePositionResponse) => void;
  onBookingStatus?: (status: BookingStatusMessage) => void;
}

/**
 * Hook for real-time ticket updates via STOMP over SockJS.
 * Subscribes to:
 * - /topic/events/{eventId}/seats → seat availability changes
 * - /topic/events/{eventId}/queue → queue stats
 * - /user/{userId}/queue/position → personal queue position
 * - /user/{userId}/queue/booking-status → booking confirmation/expiry
 */
export function useTicketWebSocket(options: UseTicketWebSocketOptions) {
  const { eventId, userId, onQueueUpdate, onBookingStatus } = options;
  const clientRef = useRef<Client | null>(null);
  const applySeatUpdate = useTicketStore((s) => s.applySeatUpdate);

  const connect = useCallback(() => {
    if (clientRef.current?.connected) return;

    const client = new Client({
      webSocketFactory: () => new SockJS(WS_URL),
      reconnectDelay: 5000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
    });

    client.onConnect = () => {
      // Subscribe to seat availability for the event
      if (eventId) {
        client.subscribe(`/topic/events/${eventId}/seats`, (message) => {
          const update: SeatUpdateMessage = JSON.parse(message.body);
          applySeatUpdate(update);
        });

        client.subscribe(`/topic/events/${eventId}/queue`, (message) => {
          // Queue stats broadcast
          console.log('Queue stats:', JSON.parse(message.body));
        });
      }

      // Subscribe to personal queue position updates
      if (userId) {
        client.subscribe(`/user/${userId}/queue/position`, (message) => {
          const position: QueuePositionResponse = JSON.parse(message.body);
          onQueueUpdate?.(position);
        });

        client.subscribe(`/user/${userId}/queue/booking-status`, (message) => {
          const status: BookingStatusMessage = JSON.parse(message.body);
          onBookingStatus?.(status);
        });
      }
    };

    client.onStompError = (frame) => {
      console.error('STOMP error:', frame.headers.message);
    };

    client.activate();
    clientRef.current = client;
  }, [eventId, userId, applySeatUpdate, onQueueUpdate, onBookingStatus]);

  useEffect(() => {
    connect();
    return () => {
      clientRef.current?.deactivate();
      clientRef.current = null;
    };
  }, [connect]);

  return {
    isConnected: clientRef.current?.connected ?? false,
  };
}
