import { useEffect, useRef } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Loader2 } from 'lucide-react';
import toast from 'react-hot-toast';

import { useAuthStore } from '@/stores/authStore';
import { userApi } from '@/api/user.api';

export function OAuth2RedirectPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const setCredentials = useAuthStore((state) => state.setCredentials);
  const processed = useRef(false);

  useEffect(() => {
    if (processed.current) return;
    processed.current = true;

    const accessToken = searchParams.get('access_token');
    const refreshToken = searchParams.get('refresh_token');
    const error = searchParams.get('error');

    if (error) {
      toast.error(`OAuth2 login failed: ${error}`);
      navigate('/login', { replace: true });
      return;
    }

    if (accessToken && refreshToken) {
      // Store tokens temporarily to make API call
      localStorage.setItem('accessToken', accessToken);
      localStorage.setItem('refreshToken', refreshToken);

      // Fetch user info with the new token
      userApi
        .getMe()
        .then((userResponse) => {
          setCredentials({
            user: {
              id: userResponse.id,
              email: userResponse.email,
              firstName: userResponse.firstName,
              lastName: userResponse.lastName,
              profilePicture: userResponse.profilePicture ?? null,
              roles: userResponse.roles,
              mfaEnabled: userResponse.mfaEnabled,
              emailVerified: userResponse.emailVerified,
            },
            accessToken,
            refreshToken,
          });
          toast.success('OAuth2 login successful!');
          navigate('/dashboard', { replace: true });
        })
        .catch(() => {
          localStorage.removeItem('accessToken');
          localStorage.removeItem('refreshToken');
          toast.error('Failed to fetch user information after OAuth2 login.');
          navigate('/login', { replace: true });
        });
    } else {
      toast.error('Invalid OAuth2 response. Missing tokens.');
      navigate('/login', { replace: true });
    }
  }, [searchParams, navigate, setCredentials]);

  return (
    <div className="min-h-screen flex flex-col items-center justify-center gap-4">
      <Loader2 className="h-10 w-10 animate-spin text-primary" />
      <p className="text-muted-foreground text-lg">Processing OAuth2 login...</p>
    </div>
  );
}
