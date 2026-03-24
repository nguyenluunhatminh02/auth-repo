import { useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useTicketStore } from '@/stores/ticketStore';
import { useAuthStore } from '@/stores/authStore';
import { useTicketWebSocket } from '@/hooks/useTicketWebSocket';
import { queueApi } from '@/api/ticket.api';
import { Card, CardContent } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Badge } from '@/components/ui/Badge';
import { Users, Clock, ArrowRight, Loader2 } from 'lucide-react';
import toast from 'react-hot-toast';
import { useQuery } from '@tanstack/react-query';

export function QueuePage() {
  const { eventId } = useParams<{ eventId: string }>();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const { queuePosition, setQueuePosition } = useTicketStore();

  // Poll queue position
  const { data: position } = useQuery({
    queryKey: ['queue-position', eventId],
    queryFn: () => queueApi.getPosition(eventId!),
    enabled: !!eventId,
    refetchInterval: 3000,
  });

  useEffect(() => {
    if (position) setQueuePosition(position);
  }, [position, setQueuePosition]);

  // WebSocket for real-time updates
  useTicketWebSocket({
    eventId,
    userId: user?.id,
    onQueueUpdate: (pos) => {
      setQueuePosition(pos);
      if (pos.status === 'ACTIVE') {
        toast.success("It's your turn! You can now select tickets.");
      }
    },
  });

  const current = queuePosition || position;

  if (!current) {
    return (
      <div className="flex flex-col items-center justify-center py-16 space-y-4">
        <Loader2 className="h-8 w-8 animate-spin text-primary" />
        <p className="text-muted-foreground">Loading queue position...</p>
      </div>
    );
  }

  const isActive = current.status === 'ACTIVE';
  const isWaiting = current.status === 'WAITING';

  return (
    <div className="max-w-lg mx-auto space-y-6 py-8">
      {/* Animated Header */}
      <div className="text-center">
        <div className="relative inline-block">
          <div className="absolute inset-0 animate-ping rounded-full bg-purple-400 opacity-20" />
          <div className="relative bg-gradient-to-br from-purple-600 to-indigo-700 rounded-full p-6">
            <Users className="h-12 w-12 text-white" />
          </div>
        </div>
        <h1 className="text-2xl font-bold mt-6">{current.eventName}</h1>
        <p className="text-muted-foreground">
          {isWaiting ? 'You are in the virtual queue' : isActive ? "It's your turn!" : 'Queue session ended'}
        </p>
      </div>

      {/* Position Card */}
      <Card className={isActive ? 'border-green-300 bg-green-50' : ''}>
        <CardContent className="p-6 space-y-4">
          <div className="flex justify-between items-center">
            <span className="text-sm text-muted-foreground">Status</span>
            <Badge variant={isActive ? 'default' : 'secondary'}>{current.status}</Badge>
          </div>

          {isWaiting && (
            <>
              <div className="text-center py-4">
                <div className="text-6xl font-bold text-primary">{current.position}</div>
                <p className="text-sm text-muted-foreground">Your position</p>
              </div>

              <div className="grid grid-cols-2 gap-4 text-center">
                <div className="bg-muted rounded-lg p-3">
                  <div className="text-2xl font-bold">{current.aheadOfYou}</div>
                  <p className="text-xs text-muted-foreground">Ahead of you</p>
                </div>
                <div className="bg-muted rounded-lg p-3">
                  <div className="text-2xl font-bold">{current.totalInQueue}</div>
                  <p className="text-xs text-muted-foreground">Total in queue</p>
                </div>
              </div>

              {current.estimatedWaitSeconds > 0 && (
                <div className="flex items-center justify-center gap-2 text-sm text-muted-foreground">
                  <Clock className="h-4 w-4" />
                  Estimated wait: ~{Math.ceil(current.estimatedWaitSeconds / 60)} minutes
                </div>
              )}

              {/* Queue animation */}
              <div className="flex justify-center gap-1 py-2">
                {[0, 1, 2, 3, 4].map((i) => (
                  <div
                    key={i}
                    className="w-2 h-2 rounded-full bg-primary animate-bounce"
                    style={{ animationDelay: `${i * 0.15}s` }}
                  />
                ))}
              </div>
              <p className="text-xs text-center text-muted-foreground">
                Please keep this page open. You'll be notified when it's your turn.
              </p>
            </>
          )}

          {isActive && (
            <div className="text-center space-y-4">
              <div className="bg-green-100 rounded-lg p-4">
                <h3 className="font-bold text-green-800 text-lg">🎉 It&apos;s Your Turn!</h3>
                <p className="text-green-700 text-sm mt-1">
                  You have {current.expiresAt
                    ? Math.ceil((new Date(current.expiresAt).getTime() - Date.now()) / 60000)
                    : 15} minutes to complete your booking.
                </p>
              </div>
              <Button size="lg" className="w-full gap-2" onClick={() => navigate(`/events/${current.eventId}`)}>
                Select Tickets <ArrowRight className="h-4 w-4" />
              </Button>
            </div>
          )}
        </CardContent>
      </Card>

      <Button variant="ghost" className="w-full" onClick={() => navigate('/events')}>
        Leave Queue
      </Button>
    </div>
  );
}
