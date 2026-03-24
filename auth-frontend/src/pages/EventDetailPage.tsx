import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Calendar, Clock, MapPin, Users, Ticket, AlertTriangle, ArrowLeft,
} from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Separator } from '@/components/ui/Separator';
import { eventsApi, bookingsApi, queueApi } from '@/api/ticket.api';
import { useTicketStore } from '@/stores/ticketStore';
import { useAuthStore } from '@/stores/authStore';
import { useTicketWebSocket } from '@/hooks/useTicketWebSocket';
import { SeatMap } from '@/components/tickets/SeatMap';
import { TierSelector } from '@/components/tickets/TierSelector';
import { CountdownTimer } from '@/components/tickets/CountdownTimer';
import toast from 'react-hot-toast';
import type { TicketTier } from '@/types/ticket.types';

export function EventDetailPage() {
  const { eventId } = useParams<{ eventId: string }>();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);

  const {
    selectedSeats, clearSelectedSeats, setActiveReservation,
    setQueuePosition, setSeatMap, seatMap,
  } = useTicketStore();

  const [selectedTier, setSelectedTier] = useState<TicketTier | null>(null);
  const [quantity, setQuantity] = useState(1);
  const [reserving, setReserving] = useState(false);

  // Fetch event details
  const { data: event, isLoading } = useQuery({
    queryKey: ['event', eventId],
    queryFn: () => eventsApi.getById(eventId!),
    enabled: !!eventId,
  });

  // Fetch seat map
  const { data: seatMapData } = useQuery({
    queryKey: ['seatMap', eventId],
    queryFn: () => eventsApi.getSeatMap(eventId!),
    enabled: !!eventId,
  });

  useEffect(() => {
    if (seatMapData) setSeatMap(seatMapData);
  }, [seatMapData, setSeatMap]);

  // WebSocket for real-time seat updates
  useTicketWebSocket({
    eventId,
    userId: user?.id,
    onQueueUpdate: (pos) => setQueuePosition(pos),
    onBookingStatus: (status) => {
      if (status.status === 'CONFIRMED') {
        toast.success(status.message);
      }
    },
  });

  const handleReserve = async () => {
    if (!isAuthenticated) {
      navigate('/login');
      return;
    }
    if (!eventId || !selectedTier) return;

    setReserving(true);
    try {
      const request = selectedSeats.length > 0
        ? { eventId, tierId: selectedTier.id, seatIds: selectedSeats.map((s) => s.id) }
        : { eventId, tierId: selectedTier.id, quantity };

      const reservation = await bookingsApi.reserve(request);
      setActiveReservation(reservation);
      clearSelectedSeats();
      toast.success('Seats reserved! Complete payment within the time limit.');
      navigate(`/checkout/${reservation.id}`);
    } catch (err: any) {
      const msg = err?.response?.data?.message || 'Failed to reserve tickets';
      if (err?.response?.data?.errorCode === 'TICKET_LIMIT_EXCEEDED') {
        toast.error('You have reached the ticket limit for this event.');
      } else {
        toast.error(msg);
      }
    } finally {
      setReserving(false);
    }
  };

  const handleJoinQueue = async () => {
    if (!isAuthenticated) {
      navigate('/login');
      return;
    }
    if (!eventId) return;
    try {
      const pos = await queueApi.join(eventId);
      setQueuePosition(pos);
      navigate(`/queue/${eventId}`);
    } catch (err: any) {
      toast.error(err?.response?.data?.message || 'Failed to join queue');
    }
  };

  if (isLoading) {
    return (
      <div className="animate-pulse space-y-6">
        <div className="h-64 bg-muted rounded-xl" />
        <div className="h-8 bg-muted rounded w-1/2" />
        <div className="h-4 bg-muted rounded w-3/4" />
      </div>
    );
  }

  if (!event) {
    return <div className="text-center py-16 text-muted-foreground">Event not found</div>;
  }

  const date = new Date(event.eventDate);
  const isOnSale = event.status === 'ON_SALE';
  const isSoldOut = event.status === 'SOLD_OUT';
  const totalSelected = selectedSeats.length || quantity;
  const estimatedTotal = selectedTier
    ? selectedSeats.length > 0
      ? selectedSeats.reduce((sum, s) => sum + s.price, 0)
      : selectedTier.price * quantity
    : 0;

  return (
    <div className="space-y-6">
      <Button variant="ghost" onClick={() => navigate('/events')} className="gap-2">
        <ArrowLeft className="h-4 w-4" /> Back to Events
      </Button>

      {/* Hero */}
      <div className="relative overflow-hidden rounded-2xl bg-gradient-to-br from-purple-600 to-indigo-800 p-8 md:p-12 text-white">
        {event.coverImageUrl && (
          <img src={event.coverImageUrl} alt="" className="absolute inset-0 w-full h-full object-cover opacity-30" />
        )}
        <div className="relative z-10">
          <Badge className="mb-4 bg-white/20">{event.category}</Badge>
          <h1 className="text-3xl md:text-4xl font-bold mb-2">{event.name}</h1>
          {event.artistName && <p className="text-purple-100 text-lg">{event.artistName}</p>}
          <div className="flex flex-wrap gap-6 mt-6 text-sm">
            <span className="flex items-center gap-2">
              <Calendar className="h-4 w-4" />
              {date.toLocaleDateString('en-US', { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' })}
            </span>
            {event.doorsOpenAt && (
              <span className="flex items-center gap-2">
                <Clock className="h-4 w-4" />
                Doors {new Date(event.doorsOpenAt).toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' })}
              </span>
            )}
            {event.venue && (
              <span className="flex items-center gap-2">
                <MapPin className="h-4 w-4" />
                {event.venue.name}, {event.venue.city}
              </span>
            )}
            <span className="flex items-center gap-2">
              <Users className="h-4 w-4" />
              {event.availableTickets.toLocaleString()} available
            </span>
          </div>
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        {/* Left: Details + Seat Map */}
        <div className="lg:col-span-2 space-y-6">
          {event.description && (
            <Card>
              <CardHeader><CardTitle>About</CardTitle></CardHeader>
              <CardContent>
                <p className="text-muted-foreground whitespace-pre-line">{event.description}</p>
              </CardContent>
            </Card>
          )}

          {seatMap && seatMap.sections.length > 0 && isOnSale && (
            <Card>
              <CardHeader><CardTitle>Select Your Seats</CardTitle></CardHeader>
              <CardContent>
                <SeatMap eventId={eventId!} />
              </CardContent>
            </Card>
          )}
        </div>

        {/* Right: Booking sidebar */}
        <div className="space-y-4">
          {isSoldOut ? (
            <Card className="border-red-200">
              <CardContent className="p-6 text-center">
                <AlertTriangle className="h-12 w-12 mx-auto text-red-500 mb-3" />
                <h3 className="text-xl font-bold text-red-600">Sold Out</h3>
                <p className="text-muted-foreground mt-2">This event is completely sold out.</p>
              </CardContent>
            </Card>
          ) : isOnSale ? (
            <>
              {/* Tier Selector */}
              {event.ticketTiers && (
                <TierSelector
                  tiers={event.ticketTiers}
                  selectedTier={selectedTier}
                  onSelect={setSelectedTier}
                  quantity={quantity}
                  onQuantityChange={setQuantity}
                  maxPerUser={event.maxTicketsPerUser || 6}
                />
              )}

              {/* Summary */}
              {selectedTier && (
                <Card>
                  <CardContent className="p-4 space-y-3">
                    <div className="flex justify-between text-sm">
                      <span className="text-muted-foreground">
                        {totalSelected} × {selectedTier.name}
                      </span>
                      <span className="font-medium">${estimatedTotal.toFixed(2)}</span>
                    </div>
                    <Separator />
                    <div className="flex justify-between font-bold">
                      <span>Total</span>
                      <span className="text-primary">${estimatedTotal.toFixed(2)}</span>
                    </div>
                    <Button
                      className="w-full"
                      size="lg"
                      disabled={reserving || !selectedTier || totalSelected === 0}
                      onClick={handleReserve}
                    >
                      {reserving ? (
                        <span className="flex items-center gap-2">
                          <span className="animate-spin rounded-full h-4 w-4 border-b-2 border-white" />
                          Reserving...
                        </span>
                      ) : (
                        <span className="flex items-center gap-2">
                          <Ticket className="h-4 w-4" />
                          Reserve Tickets
                        </span>
                      )}
                    </Button>
                    {event.maxTicketsPerUser && (
                      <p className="text-xs text-center text-muted-foreground">
                        Max {event.maxTicketsPerUser} tickets per person
                      </p>
                    )}
                  </CardContent>
                </Card>
              )}

              {/* Queue option */}
              {event.queueEnabled && (
                <Card>
                  <CardContent className="p-4 text-center">
                    <p className="text-sm text-muted-foreground mb-3">
                      High demand event? Join the virtual queue.
                    </p>
                    <Button variant="outline" className="w-full" onClick={handleJoinQueue}>
                      Join Queue
                    </Button>
                  </CardContent>
                </Card>
              )}
            </>
          ) : (
            <Card>
              <CardContent className="p-6 text-center">
                <Ticket className="h-12 w-12 mx-auto text-muted-foreground mb-3" />
                <h3 className="font-semibold">Not Yet On Sale</h3>
                {event.onSaleAt && (
                  <p className="text-sm text-muted-foreground mt-2">
                    Sales start {new Date(event.onSaleAt).toLocaleString()}
                  </p>
                )}
                {event.onSaleAt && (
                  <div className="mt-4">
                    <CountdownTimer targetDate={event.onSaleAt} label="Sale starts in" />
                  </div>
                )}
              </CardContent>
            </Card>
          )}
        </div>
      </div>
    </div>
  );
}
