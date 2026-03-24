import { useNavigate, useLocation } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { Loader2, ShieldCheck } from 'lucide-react';
import toast from 'react-hot-toast';

import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Label } from '@/components/ui/Label';
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/Card';
import { mfaVerifySchema, type MfaVerifyFormData } from '@/lib/validations';
import { authApi } from '@/api/auth.api';
import { useAuthStore } from '@/stores/authStore';
import { useDeviceId } from '@/hooks/useDeviceId';

export function MfaVerifyPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { deviceId, deviceName, deviceType } = useDeviceId();
  const setCredentials = useAuthStore((state) => state.setCredentials);
  const mfaToken = useAuthStore((state) => state.mfaToken) || location.state?.mfaToken;

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<MfaVerifyFormData>({
    resolver: zodResolver(mfaVerifySchema),
    defaultValues: {
      totpCode: '',
    },
  });

  const verifyMutation = useMutation({
    mutationFn: authApi.verifyMfa,
    onSuccess: (response) => {
      if (response.accessToken && response.user) {
        setCredentials({
          user: response.user,
          accessToken: response.accessToken,
          refreshToken: response.refreshToken,
        });
        toast.success('MFA verified successfully!');
        navigate('/dashboard');
      }
    },
    onError: (error: { message?: string }) => {
      toast.error(error.message || 'Invalid TOTP code. Please try again.');
    },
  });

  const onSubmit = (data: MfaVerifyFormData) => {
    if (!mfaToken) {
      toast.error('Session expired. Please login again.');
      navigate('/login');
      return;
    }
    verifyMutation.mutate({
      mfaToken,
      totpCode: data.totpCode,
      deviceId,
      deviceName,
      deviceType,
    });
  };

  if (!mfaToken) {
    navigate('/login');
    return null;
  }

  return (
    <Card>
      <CardHeader className="space-y-1">
        <div className="flex justify-center mb-4">
          <div className="p-3 rounded-full bg-primary/10">
            <ShieldCheck className="h-8 w-8 text-primary" />
          </div>
        </div>
        <CardTitle className="text-2xl font-bold text-center">Two-Factor Authentication</CardTitle>
        <CardDescription className="text-center">
          Enter the 6-digit code from your authenticator app
        </CardDescription>
      </CardHeader>
      <form onSubmit={handleSubmit(onSubmit)}>
        <CardContent className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor="totpCode">Verification Code</Label>
            <Input
              id="totpCode"
              type="text"
              inputMode="numeric"
              pattern="[0-9]*"
              maxLength={6}
              placeholder="000000"
              autoComplete="one-time-code"
              className="text-center text-2xl tracking-widest"
              {...register('totpCode')}
            />
            {errors.totpCode && (
              <p className="text-sm text-destructive text-center">{errors.totpCode.message}</p>
            )}
          </div>
        </CardContent>

        <CardFooter className="flex flex-col gap-4">
          <Button
            type="submit"
            className="w-full"
            disabled={verifyMutation.isPending}
          >
            {verifyMutation.isPending && (
              <Loader2 className="mr-2 h-4 w-4 animate-spin" />
            )}
            Verify
          </Button>

          <Button
            type="button"
            variant="ghost"
            className="w-full"
            onClick={() => navigate('/login')}
          >
            Back to Login
          </Button>
        </CardFooter>
      </form>
    </Card>
  );
}
