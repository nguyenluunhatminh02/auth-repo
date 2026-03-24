import { Outlet, Link, useLocation, useNavigate } from 'react-router-dom';
import { Sparkles, User, Smartphone, KeyRound, LogOut, LayoutDashboard, CalendarDays, Ticket, Settings } from 'lucide-react';
import { useAuthStore, selectUser } from '@/stores/authStore';
import { authApi } from '@/api/auth.api';
import { Button } from '@/components/ui/Button';
import toast from 'react-hot-toast';
import { cn } from '@/lib/utils';

const publicNavItems = [
  { path: '/events', label: 'Events', icon: CalendarDays },
];

const authNavItems = [
  { path: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { path: '/events', label: 'Events', icon: CalendarDays },
  { path: '/tickets', label: 'My Tickets', icon: Ticket },
  { path: '/devices', label: 'Devices', icon: Smartphone },
  { path: '/security', label: 'Security', icon: KeyRound },
  { path: '/profile', label: 'Profile', icon: User },
];

const adminNavItems = [
  { path: '/admin/events', label: 'Manage Events', icon: Settings },
];

export function AppLayout() {
  const user = useAuthStore(selectUser);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const logout = useAuthStore((state) => state.logout);
  const location = useLocation();
  const navigate = useNavigate();

  const isAdmin = user?.roles?.some((r) => r === 'ROLE_ADMIN' || r === 'ADMIN');
  const navItems = isAuthenticated
    ? [...authNavItems, ...(isAdmin ? adminNavItems : [])]
    : publicNavItems;

  const handleLogout = async () => {
    try {
      const refreshToken = localStorage.getItem('refreshToken');
      if (refreshToken) {
        await authApi.logout({ refreshToken });
      }
    } catch {
      // Ignore error, we're logging out anyway
    } finally {
      logout();
      toast.success('Logged out successfully');
      navigate('/login');
    }
  };

  return (
    <div className="min-h-screen bg-background">
      {/* Header */}
      <header className="sticky top-0 z-50 w-full border-b border-purple-100 bg-white/80 backdrop-blur-xl supports-[backdrop-filter]:bg-white/60">
        <div className="container mx-auto flex h-16 items-center justify-between px-4">
          <Link to={isAuthenticated ? '/dashboard' : '/events'} className="flex items-center gap-2 group">
            <div className="relative">
              <Sparkles className="h-7 w-7 text-purple-600 group-hover:text-purple-500 transition-colors" />
              <div className="absolute inset-0 animate-sparkle opacity-0 group-hover:opacity-100">
                <Sparkles className="h-7 w-7 text-purple-400" />
              </div>
            </div>
            <div className="flex flex-col">
              <span className="text-lg font-bold gradient-eras-text leading-tight">TicketVerse</span>
              <span className="text-[10px] text-purple-400 font-medium -mt-0.5 hidden sm:block">Concert Booking Platform</span>
            </div>
          </Link>

          <nav className="hidden md:flex items-center gap-1">
            {navItems.map((item) => {
              const Icon = item.icon;
              const isActive = location.pathname === item.path ||
                (item.path !== '/events' && location.pathname.startsWith(item.path));
              return (
                <Link
                  key={item.path}
                  to={item.path}
                  className={cn(
                    'flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium transition-all duration-200',
                    isActive
                      ? 'bg-purple-600 text-white shadow-md shadow-purple-200'
                      : 'text-gray-600 hover:bg-purple-50 hover:text-purple-700'
                  )}
                >
                  <Icon className="h-4 w-4" />
                  {item.label}
                </Link>
              );
            })}
          </nav>

          <div className="flex items-center gap-3">
            {isAuthenticated ? (
              <>
                <span className="text-sm text-gray-500 hidden sm:block">
                  {user?.firstName} {user?.lastName}
                </span>
                <Button
                  variant="ghost"
                  size="icon"
                  onClick={handleLogout}
                  title="Logout"
                  className="hover:bg-purple-50 hover:text-purple-700"
                >
                  <LogOut className="h-4 w-4" />
                </Button>
              </>
            ) : (
              <div className="flex items-center gap-2">
                <Link to="/login">
                  <Button variant="ghost" size="sm" className="text-purple-700 hover:bg-purple-50">
                    Sign In
                  </Button>
                </Link>
                <Link to="/register">
                  <Button size="sm" className="bg-purple-600 hover:bg-purple-700 text-white shadow-md shadow-purple-200">
                    Sign Up
                  </Button>
                </Link>
              </div>
            )}
          </div>
        </div>
      </header>

      {/* Mobile navigation */}
      {isAuthenticated && (
        <nav className="md:hidden fixed bottom-0 left-0 right-0 z-50 border-t border-purple-100 bg-white/95 backdrop-blur-xl">
          <div className="flex justify-around">
            {navItems.slice(0, 5).map((item) => {
              const Icon = item.icon;
              const isActive = location.pathname === item.path;
              return (
                <Link
                  key={item.path}
                  to={item.path}
                  className={cn(
                    'flex flex-col items-center gap-1 py-3 px-3 text-xs transition-colors',
                    isActive
                      ? 'text-purple-600'
                      : 'text-gray-400 hover:text-purple-500'
                  )}
                >
                  <Icon className="h-5 w-5" />
                  {item.label}
                </Link>
              );
            })}
          </div>
        </nav>
      )}

      {/* Main content */}
      <main className="container mx-auto px-4 py-8 pb-24 md:pb-8">
        <Outlet />
      </main>

      {/* Footer */}
      <footer className="border-t border-purple-50 bg-white/50 py-6 md:pb-6">
        <div className="container mx-auto px-4 text-center">
          <p className="text-sm text-gray-400">
            © {new Date().getFullYear()} TicketVerse — Concert Booking Platform. Built with ✨
          </p>
        </div>
      </footer>
    </div>
  );
}
