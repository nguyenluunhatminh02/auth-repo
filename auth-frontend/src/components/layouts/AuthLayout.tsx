import { Outlet, Link } from 'react-router-dom';
import { Sparkles } from 'lucide-react';

export function AuthLayout() {
  return (
    <div className="min-h-screen flex flex-col bg-gradient-to-br from-purple-50 via-white to-indigo-50">
      {/* Decorative elements */}
      <div className="fixed inset-0 overflow-hidden pointer-events-none">
        <div className="absolute -top-40 -right-40 w-80 h-80 bg-purple-200/30 rounded-full blur-3xl" />
        <div className="absolute -bottom-40 -left-40 w-80 h-80 bg-indigo-200/30 rounded-full blur-3xl" />
        <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-96 h-96 bg-pink-100/20 rounded-full blur-3xl" />
      </div>

      <div className="flex-1 flex items-center justify-center p-4 relative z-10">
        <div className="w-full max-w-md">
          <Link to="/events" className="flex items-center justify-center gap-2 mb-8 group">
            <Sparkles className="h-8 w-8 text-purple-600 group-hover:text-purple-500 transition-colors animate-float" />
            <div className="flex flex-col items-center">
              <span className="text-2xl font-bold gradient-eras-text">TicketVerse</span>
              <span className="text-xs text-purple-400 font-medium">Concert Booking Platform</span>
            </div>
          </Link>
          <Outlet />
        </div>
      </div>
      <footer className="py-4 text-center text-sm text-purple-300 relative z-10">
        &copy; {new Date().getFullYear()} TicketVerse. All rights reserved.
      </footer>
    </div>
  );
}
