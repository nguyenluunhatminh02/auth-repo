import { useAuthStore } from '@/stores/authStore';

/**
 * Custom hook for authentication actions.
 * This is a convenience wrapper around the Zustand auth store.
 */
export function useAuth() {
  const store = useAuthStore();

  return {
    user: store.user,
    isAuthenticated: store.isAuthenticated,
    isLoading: store.isLoading,
    mfaPending: store.mfaPending,
    mfaToken: store.mfaToken,
    setCredentials: store.setCredentials,
    setMfaPending: store.setMfaPending,
    clearMfaPending: store.clearMfaPending,
    updateUser: store.updateUser,
    updateTokens: store.updateTokens,
    logout: store.logout,
  };
}
