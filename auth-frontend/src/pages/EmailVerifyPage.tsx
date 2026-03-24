import { useEffect, useRef } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import { Loader2, CheckCircle, XCircle, Mail } from 'lucide-react';

import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/Card';
import { authApi } from '@/api/auth.api';

export function EmailVerifyPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const processed = useRef(false);

  const verifyMutation = useMutation({
    mutationFn: authApi.verifyEmail,
  });

  useEffect(() => {
    if (processed.current || !token) return;
    processed.current = true;
    verifyMutation.mutate(token);
  }, [token, verifyMutation]);

  // Determine status based on token presence and mutation state
  const getStatus = () => {
    if (!token) return 'no-token';
    if (verifyMutation.isPending) return 'loading';
    if (verifyMutation.isSuccess) return 'success';
    if (verifyMutation.isError) return 'error';
    return 'loading';
  };

  const status = getStatus();

  const getMessage = () => {
    if (!token) return 'No verification token provided.';
    if (verifyMutation.isSuccess) {
      return verifyMutation.data?.message || 'Your email has been verified successfully!';
    }
    if (verifyMutation.isError) {
      const error = verifyMutation.error as { message?: string };
      return error.message || 'Email verification failed. The link may be expired or invalid.';
    }
    return 'Verifying your email...';
  };

  const message = getMessage();

  return (
    <Card className="w-full max-w-md mx-auto">
      <CardHeader className="space-y-1 text-center">
        <div className="flex justify-center mb-4">
          {status === 'loading' && (
            <div className="h-16 w-16 rounded-full bg-muted flex items-center justify-center">
              <Loader2 className="h-8 w-8 animate-spin text-primary" />
            </div>
          )}
          {status === 'success' && (
            <div className="h-16 w-16 rounded-full bg-green-100 flex items-center justify-center">
              <CheckCircle className="h-8 w-8 text-green-600" />
            </div>
          )}
          {status === 'error' && (
            <div className="h-16 w-16 rounded-full bg-red-100 flex items-center justify-center">
              <XCircle className="h-8 w-8 text-red-600" />
            </div>
          )}
          {status === 'no-token' && (
            <div className="h-16 w-16 rounded-full bg-yellow-100 flex items-center justify-center">
              <Mail className="h-8 w-8 text-yellow-600" />
            </div>
          )}
        </div>
        <CardTitle className="text-2xl font-bold">
          {status === 'loading' && 'Verifying Email...'}
          {status === 'success' && 'Email Verified!'}
          {status === 'error' && 'Verification Failed'}
          {status === 'no-token' && 'Invalid Link'}
        </CardTitle>
        <CardDescription>
          {message}
        </CardDescription>
      </CardHeader>

      <CardContent className="text-center text-sm text-muted-foreground">
        {status === 'success' && (
          <p>You can now sign in to your account with your verified email address.</p>
        )}
        {status === 'error' && (
          <p>The verification link may have expired. Please try registering again or contact support.</p>
        )}
        {status === 'no-token' && (
          <p>Please check your email for the verification link we sent you during registration.</p>
        )}
      </CardContent>

      <CardFooter className="flex justify-center">
        {status !== 'loading' && (
          <Button asChild>
            <Link to="/login">
              {status === 'success' ? 'Sign In' : 'Back to Login'}
            </Link>
          </Button>
        )}
      </CardFooter>
    </Card>
  );
}
