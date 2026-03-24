import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Ticket, Calendar, MapPin, CheckCircle, Clock, XCircle } from 'lucide-react';
import { Card, CardContent } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { bookingsApi } from '@/api/ticket.api';
import type { ReservationResponse, ReservationStatus } from '@/types/ticket.types';

const statusConfig: Record<ReservationStatus, { color: string; icon: typeof CheckCircle; label: string }> = {
  CONFIRMED: { color: 'bg-green-100 text-green-800', icon: CheckCircle, label: 'Confirmed' },
  PENDING: { color: 'bg-amber-100 text-amber-800', icon: Clock, label: 'Pending Payment' },
  EXPIRED: { color: 'bg-gray-100 text-gray-600', icon: XCircle, label: 'Expired' },
  CANCELLED: { color: 'bg-red-100 text-red-700', icon: XCircle, label: 'Cancelled' },
};

export function MyTicketsPage() {
  const { data: reservations, isLoading } = useQuery({
    queryKey: ['my-reservations'],
    queryFn: bookingsApi.getAll,
  });

  if (isLoading) {
    return (
      <div className="space-y-4">
        <h1 className="text-3xl font-bold">My Tickets</h1>
        {Array.from({ length: 3 }).map((_, i) => (
          <Card key={i} className="animate-pulse"><CardContent className="p-6 h-32" /></Card>
        ))}
      </div>
    );
  }

  const confirmed = reservations?.filter((r) => r.status === 'CONFIRMED') || [];
  const pending = reservations?.filter((r) => r.status === 'PENDING') || [];
  const past = reservations?.filter((r) => r.status === 'EXPIRED' || r.status === 'CANCELLED') || [];

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-bold">My Tickets</h1>
        <p className="text-muted-foreground">Manage your reservations and view your tickets</p>
      </div>

      {(!reservations || reservations.length === 0) && (
        <Card>
          <CardContent className="p-12 text-center">
            <Ticket className="h-16 w-16 mx-auto text-muted-foreground mb-4" />
            <h3 className="text-xl font-semibold mb-2">No tickets yet</h3>
            <p className="text-muted-foreground mb-4">Browse events and grab your tickets!</p>
            <Link to="/events">
              <Button>Browse Events</Button>
            </Link>
          </CardContent>
        </Card>
      )}

      {pending.length > 0 && (
        <Section title="Pending Payment" reservations={pending} />
      )}
      {confirmed.length > 0 && (
        <Section title="Confirmed Tickets" reservations={confirmed} />
      )}
      {past.length > 0 && (
        <Section title="Past" reservations={past} />
      )}
    </div>
  );
}

function Section({ title, reservations }: { title: string; reservations: ReservationResponse[] }) {
  return (
    <div>
      <h2 className="text-lg font-semibold mb-3">{title}</h2>
      <div className="space-y-3">
        {reservations.map((r) => (
          <ReservationCard key={r.id} reservation={r} />
        ))}
      </div>
    </div>
  );
}

function ReservationCard({ reservation }: { reservation: ReservationResponse }) {
  const config = statusConfig[reservation.status];
  const Icon = config.icon;
  const date = new Date(reservation.eventDate);

  return (
    <Link to={reservation.status === 'PENDING' ? `/checkout/${reservation.id}` : `/events/${reservation.eventId}`}>
      <Card className="hover:shadow-md transition-shadow">
        <CardContent className="p-4 flex items-center gap-4">
          <div className="rounded-lg bg-primary/10 p-3">
            <Ticket className="h-6 w-6 text-primary" />
          </div>
          <div className="flex-1 min-w-0">
            <h3 className="font-semibold truncate">{reservation.eventName}</h3>
            <div className="flex items-center gap-3 text-xs text-muted-foreground mt-1">
              {reservation.venueName && (
                <span className="flex items-center gap-1"><MapPin className="h-3 w-3" />{reservation.venueName}</span>
              )}
              <span className="flex items-center gap-1">
                <Calendar className="h-3 w-3" />
                {date.toLocaleDateString('en-US', { month: 'short', day: 'numeric' })}
              </span>
              <span>{reservation.ticketCount} ticket(s)</span>
            </div>
          </div>
          <div className="flex flex-col items-end gap-1">
            <Badge className={config.color}>
              <Icon className="h-3 w-3 mr-1" />
              {config.label}
            </Badge>
            <span className="text-sm font-medium">
              ${reservation.totalAmount.toFixed(2)}
            </span>
          </div>
        </CardContent>
      </Card>
    </Link>
  );
}
