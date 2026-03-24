import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { CreditCard, Clock, Shield, ArrowLeft } from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Separator } from '@/components/ui/Separator';
import { Badge } from '@/components/ui/Badge';
import { bookingsApi, paymentsApi } from '@/api/ticket.api';
import { CountdownTimer } from '@/components/tickets/CountdownTimer';
import toast from 'react-hot-toast';
import type { PaymentResponse } from '@/types/ticket.types';

export function CheckoutPage() {
  const { reservationId } = useParams<{ reservationId: string }>();
  const navigate = useNavigate();
  const [paying, setPaying] = useState(false);
  const [payment, setPayment] = useState<PaymentResponse | null>(null);

  const { data: reservation, isLoading } = useQuery({
    queryKey: ['reservation', reservationId],
    queryFn: () => bookingsApi.getById(reservationId!),
    enabled: !!reservationId,
    refetchInterval: 10000, // Poll for status updates
  });

  // Redirect if reservation not pending
  useEffect(() => {
    if (reservation && reservation.status !== 'PENDING') {
      if (reservation.status === 'CONFIRMED') {
        navigate(`/tickets`);
      } else {
        navigate('/events');
      }
    }
  }, [reservation, navigate]);

  const handlePay = async () => {
    if (!reservationId) return;
    setPaying(true);
    try {
      const paymentResponse = await paymentsApi.initiate({ reservationId });
      setPayment(paymentResponse);
      // In production, you'd use Stripe Elements with clientSecret here
      // For now, show payment intent created
      toast.success('Payment initiated! In production, Stripe checkout would appear here.');
    } catch (err: any) {
      toast.error(err?.response?.data?.message || 'Payment failed');
    } finally {
      setPaying(false);
    }
  };

  const handleCancel = async () => {
    if (!reservationId) return;
    try {
      await bookingsApi.cancel(reservationId);
      toast.success('Reservation cancelled');
      navigate('/events');
    } catch (err: any) {
      toast.error(err?.response?.data?.message || 'Failed to cancel');
    }
  };

  if (isLoading) {
    return <div className="animate-pulse space-y-4"><div className="h-64 bg-muted rounded-xl" /></div>;
  }

  if (!reservation) {
    return <div className="text-center py-16 text-muted-foreground">Reservation not found</div>;
  }

  return (
    <div className="max-w-2xl mx-auto space-y-6">
      <Button variant="ghost" onClick={() => navigate(-1)} className="gap-2">
        <ArrowLeft className="h-4 w-4" /> Back
      </Button>

      <div className="text-center">
        <h1 className="text-3xl font-bold">Checkout</h1>
        <p className="text-muted-foreground">Complete your payment to confirm your tickets</p>
      </div>

      {/* Countdown Timer */}
      {reservation.expiresAt && (
        <div className="bg-amber-50 border border-amber-200 rounded-xl p-4 text-center">
          <div className="flex items-center justify-center gap-2 text-amber-700 mb-2">
            <Clock className="h-5 w-5" />
            <span className="font-medium">Reservation expires in</span>
          </div>
          <CountdownTimer
            targetDate={reservation.expiresAt}
            label=""
            onExpire={() => {
              toast.error('Your reservation has expired');
              navigate('/events');
            }}
          />
        </div>
      )}

      {/* Order Summary */}
      <Card>
        <CardHeader>
          <CardTitle>Order Summary</CardTitle>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="flex justify-between items-start">
            <div>
              <h3 className="font-semibold">{reservation.eventName}</h3>
              {reservation.venueName && (
                <p className="text-sm text-muted-foreground">{reservation.venueName}</p>
              )}
              <p className="text-sm text-muted-foreground">
                {new Date(reservation.eventDate).toLocaleDateString('en-US', {
                  weekday: 'long', month: 'long', day: 'numeric', year: 'numeric',
                })}
              </p>
            </div>
            <Badge>{reservation.status}</Badge>
          </div>

          <Separator />

          {reservation.items.map((item) => (
            <div key={item.id} className="flex justify-between text-sm">
              <span className="text-muted-foreground">
                {item.tierName || 'Ticket'} {item.seatLabel ? `— ${item.seatLabel}` : ''}
              </span>
              <span className="font-medium">${item.price.toFixed(2)}</span>
            </div>
          ))}

          <Separator />

          <div className="flex justify-between text-lg font-bold">
            <span>Total</span>
            <span className="text-primary">
              ${reservation.totalAmount.toFixed(2)} {reservation.currency}
            </span>
          </div>
        </CardContent>
      </Card>

      {/* Payment Section */}
      <Card>
        <CardContent className="p-6 space-y-4">
          {payment ? (
            <div className="text-center space-y-3">
              <CreditCard className="h-12 w-12 mx-auto text-primary" />
              <h3 className="font-semibold">Payment Processing</h3>
              <p className="text-sm text-muted-foreground">
                Payment ID: {payment.providerPaymentId}
              </p>
              <Badge>{payment.status}</Badge>
              {/* In production: Stripe Elements form would go here using payment.clientSecret */}
              <p className="text-xs text-muted-foreground">
                In production, Stripe Elements checkout form would appear here with the client secret.
              </p>
            </div>
          ) : (
            <>
              <div className="flex items-center gap-2 text-sm text-muted-foreground mb-4">
                <Shield className="h-4 w-4" />
                <span>Secure payment powered by Stripe</span>
              </div>
              <Button className="w-full" size="lg" onClick={handlePay} disabled={paying}>
                {paying ? (
                  <span className="flex items-center gap-2">
                    <span className="animate-spin rounded-full h-4 w-4 border-b-2 border-white" />
                    Processing...
                  </span>
                ) : (
                  <span className="flex items-center gap-2">
                    <CreditCard className="h-4 w-4" />
                    Pay ${reservation.totalAmount.toFixed(2)}
                  </span>
                )}
              </Button>
            </>
          )}

          <Button variant="outline" className="w-full" onClick={handleCancel}>
            Cancel Reservation
          </Button>
        </CardContent>
      </Card>
    </div>
  );
}
