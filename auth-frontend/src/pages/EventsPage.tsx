import { useEffect } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import { Calendar, MapPin, Music, Search, Ticket, Users, Flame, ArrowRight, Sparkles } from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { eventsApi } from '@/api/ticket.api';
import { useTicketStore } from '@/stores/ticketStore';
import type { EventResponse, EventCategory } from '@/types/ticket.types';
import { useState } from 'react';

const categoryConfig: Record<EventCategory, { bg: string; text: string; icon: string; gradient: string }> = {
  CONCERT: { bg: 'bg-purple-500/90', text: 'text-white', icon: '🎵', gradient: 'from-purple-600 to-pink-600' },
  SPORTS: { bg: 'bg-emerald-500/90', text: 'text-white', icon: '⚽', gradient: 'from-emerald-600 to-teal-600' },
  THEATER: { bg: 'bg-amber-500/90', text: 'text-white', icon: '🎭', gradient: 'from-amber-600 to-orange-600' },
  COMEDY: { bg: 'bg-pink-500/90', text: 'text-white', icon: '😂', gradient: 'from-pink-600 to-rose-600' },
  FESTIVAL: { bg: 'bg-blue-500/90', text: 'text-white', icon: '🎪', gradient: 'from-blue-600 to-indigo-600' },
  OTHER: { bg: 'bg-gray-500/90', text: 'text-white', icon: '🎫', gradient: 'from-gray-600 to-slate-600' },
};

export function EventsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [searchQuery, setSearchQuery] = useState(searchParams.get('q') || '');
  const setEvents = useTicketStore((s) => s.setEvents);

  const query = searchParams.get('q') || '';

  const { data, isLoading } = useQuery({
    queryKey: ['events', query],
    queryFn: () => (query ? eventsApi.search(query) : eventsApi.list()),
  });

  useEffect(() => {
    if (data?.content) {
      setEvents(data.content);
    }
  }, [data, setEvents]);

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    if (searchQuery.trim()) {
      setSearchParams({ q: searchQuery.trim() });
    } else {
      setSearchParams({});
    }
  };

  return (
    <div className="space-y-10">
      {/* Hero Section */}
      <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-purple-700 via-violet-600 to-indigo-800 p-8 md:p-14">
        <div className="absolute inset-0 bg-[url('data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iNjAiIGhlaWdodD0iNjAiIHZpZXdCb3g9IjAgMCA2MCA2MCIgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvc3ZnIj48ZyBmaWxsPSJub25lIiBmaWxsLXJ1bGU9ImV2ZW5vZGQiPjxnIGZpbGw9IiNmZmYiIGZpbGwtb3BhY2l0eT0iMC4wNSI+PHBhdGggZD0iTTM2IDE0djJoLTJ2LTJoMnptMCAwdjJoLTJ2LTJoMnoiLz48L2c+PC9nPjwvc3ZnPg==')] opacity-30" />
        <div className="absolute top-0 right-0 w-96 h-96 bg-pink-500/20 rounded-full blur-3xl -translate-y-1/2 translate-x-1/2" />
        <div className="absolute bottom-0 left-0 w-64 h-64 bg-blue-500/20 rounded-full blur-3xl translate-y-1/2 -translate-x-1/2" />
        <div className="relative z-10">
          <div className="flex items-center gap-2 mb-4">
            <Sparkles className="h-5 w-5 text-yellow-300" />
            <span className="text-sm font-medium text-purple-200 tracking-wide uppercase">Live Events & Concerts</span>
          </div>
          <h1 className="text-4xl md:text-6xl font-extrabold text-white mb-4 tracking-tight">
            Find Your Next
            <span className="block bg-gradient-to-r from-yellow-200 via-pink-200 to-purple-200 bg-clip-text text-transparent">
              Unforgettable Experience
            </span>
          </h1>
          <p className="text-purple-200 text-lg mb-8 max-w-xl leading-relaxed">
            Concerts, sports, theater, and more. Secure your tickets with real-time availability and virtual queue.
          </p>
          <form onSubmit={handleSearch} className="flex gap-3 max-w-lg">
            <div className="relative flex-1">
              <Search className="absolute left-4 top-1/2 -translate-y-1/2 h-5 w-5 text-gray-400" />
              <Input
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search events, artists, venues..."
                className="pl-12 h-12 bg-white/95 border-0 rounded-xl text-base shadow-lg focus:ring-2 focus:ring-pink-400"
              />
            </div>
            <Button type="submit" className="h-12 px-6 rounded-xl bg-gradient-to-r from-pink-500 to-purple-500 hover:from-pink-600 hover:to-purple-600 border-0 shadow-lg font-semibold">
              Search
            </Button>
          </form>
        </div>
        <div className="absolute -right-6 -bottom-6 opacity-[0.07]">
          <Ticket className="h-72 w-72 rotate-12" />
        </div>
      </div>

      {/* Events Grid */}
      {isLoading ? (
        <div className="grid gap-8 md:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 6 }).map((_, i) => (
            <div key={i} className="animate-pulse rounded-2xl overflow-hidden bg-white shadow-md">
              <div className="h-56 bg-gradient-to-br from-gray-200 to-gray-300" />
              <div className="p-5 space-y-3">
                <div className="h-6 bg-gray-200 rounded-lg w-3/4" />
                <div className="h-4 bg-gray-200 rounded-lg w-1/2" />
                <div className="h-4 bg-gray-200 rounded-lg w-2/3" />
              </div>
            </div>
          ))}
        </div>
      ) : (
        <>
          {data?.content && data.content.length > 0 ? (
            <div className="grid gap-8 md:grid-cols-2 lg:grid-cols-3">
              {data.content.map((event) => (
                <EventCard key={event.id} event={event} />
              ))}
            </div>
          ) : (
            <div className="text-center py-20">
              <div className="w-20 h-20 rounded-full bg-purple-100 flex items-center justify-center mx-auto mb-6">
                <Music className="h-10 w-10 text-purple-400" />
              </div>
              <h3 className="text-2xl font-bold mb-2 text-gray-800">No events found</h3>
              <p className="text-gray-500 max-w-md mx-auto">Try a different search or check back later for upcoming events.</p>
            </div>
          )}

          {data && data.totalPages > 1 && (
            <div className="flex justify-center gap-3 pt-4">
              <Button
                variant="outline"
                disabled={data.first}
                className="rounded-xl px-6"
                onClick={() =>
                  setSearchParams({ ...(query ? { q: query } : {}), page: String(data.number - 1) })
                }
              >
                Previous
              </Button>
              <span className="flex items-center px-4 text-sm font-medium text-gray-500">
                Page {data.number + 1} of {data.totalPages}
              </span>
              <Button
                variant="outline"
                disabled={data.last}
                className="rounded-xl px-6"
                onClick={() =>
                  setSearchParams({ ...(query ? { q: query } : {}), page: String(data.number + 1) })
                }
              >
                Next
              </Button>
            </div>
          )}
        </>
      )}
    </div>
  );
}

function EventCard({ event }: { event: EventResponse }) {
  const date = new Date(event.eventDate);
  const catConfig = categoryConfig[event.category] || categoryConfig.OTHER;
  const availPct = event.totalTickets > 0
    ? Math.round((event.availableTickets / event.totalTickets) * 100)
    : 0;
  const isHot = availPct <= 20 && availPct > 0;
  const isSoldOut = event.status === 'SOLD_OUT' || event.availableTickets === 0;
  const lowestPrice = event.ticketTiers && event.ticketTiers.length > 0
    ? Math.min(...event.ticketTiers.map((t) => t.price))
    : null;

  const monthStr = date.toLocaleDateString('en-US', { month: 'short' }).toUpperCase();
  const dayStr = date.getDate().toString();

  return (
    <Link to={`/events/${event.id}`} className="group block">
      <div className="relative rounded-2xl overflow-hidden bg-white shadow-md hover:shadow-2xl transition-all duration-500 transform hover:-translate-y-1">
        {/* Image Section */}
        <div className="relative h-56 overflow-hidden">
          {event.coverImageUrl ? (
            <img
              src={event.coverImageUrl}
              alt={event.name}
              className="w-full h-full object-cover group-hover:scale-110 transition-transform duration-700 ease-out"
            />
          ) : (
            <div className={`w-full h-full bg-gradient-to-br ${catConfig.gradient} flex items-center justify-center`}>
              <span className="text-6xl">{catConfig.icon}</span>
            </div>
          )}
          {/* Dark gradient overlay */}
          <div className="absolute inset-0 bg-gradient-to-t from-black/70 via-black/20 to-transparent" />

          {/* Category badge - top left */}
          <div className="absolute top-4 left-4">
            <span className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-bold uppercase tracking-wider backdrop-blur-sm ${catConfig.bg} ${catConfig.text} shadow-lg`}>
              <span>{catConfig.icon}</span>
              {event.category}
            </span>
          </div>

          {/* Date badge - top right */}
          <div className="absolute top-4 right-4">
            <div className="bg-white/95 backdrop-blur-sm rounded-xl px-3 py-2 text-center shadow-lg min-w-[56px]">
              <div className="text-[10px] font-bold text-purple-600 uppercase tracking-wider">{monthStr}</div>
              <div className="text-xl font-extrabold text-gray-900 leading-tight">{dayStr}</div>
            </div>
          </div>

          {/* Sold out overlay */}
          {isSoldOut && (
            <div className="absolute inset-0 bg-black/50 flex items-center justify-center">
              <span className="bg-red-600 text-white px-6 py-2 rounded-full text-sm font-extrabold uppercase tracking-widest shadow-lg transform -rotate-6">
                Sold Out
              </span>
            </div>
          )}

          {/* Hot / Low availability indicator - bottom right of image */}
          {!isSoldOut && isHot && (
            <div className="absolute bottom-4 right-4">
              <span className="inline-flex items-center gap-1 bg-red-500/90 backdrop-blur-sm text-white text-xs font-bold px-3 py-1.5 rounded-full shadow-lg animate-pulse">
                <Flame className="h-3.5 w-3.5" />
                Almost Gone!
              </span>
            </div>
          )}

          {/* Bottom info on image */}
          <div className="absolute bottom-4 left-4 right-20">
            <h3 className="font-bold text-xl text-white line-clamp-2 drop-shadow-lg leading-snug">
              {event.name}
            </h3>
            {event.artistName && (
              <p className="text-sm text-white/80 mt-0.5 font-medium drop-shadow-md">{event.artistName}</p>
            )}
          </div>
        </div>

        {/* Content Section */}
        <div className="p-5">
          {/* Venue & Location */}
          <div className="flex items-center gap-4 text-sm text-gray-500">
            <span className="flex items-center gap-1.5">
              <Calendar className="h-4 w-4 text-purple-400" />
              {date.toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric', year: 'numeric' })}
            </span>
            {event.venue && (
              <span className="flex items-center gap-1.5">
                <MapPin className="h-4 w-4 text-pink-400" />
                {event.venue.city}
              </span>
            )}
          </div>

          {event.venue?.name && (
            <p className="text-xs text-gray-400 mt-1 ml-[22px]">{event.venue.name}</p>
          )}

          {/* Availability bar */}
          {!isSoldOut && event.totalTickets > 0 && (
            <div className="mt-4">
              <div className="flex items-center justify-between text-xs mb-1.5">
                <span className="flex items-center gap-1 text-gray-500 font-medium">
                  <Users className="h-3.5 w-3.5" />
                  {event.availableTickets.toLocaleString()} / {event.totalTickets.toLocaleString()} available
                </span>
                <span className={`font-bold ${isHot ? 'text-red-500' : availPct <= 50 ? 'text-amber-500' : 'text-emerald-500'}`}>
                  {availPct}%
                </span>
              </div>
              <div className="w-full h-2 bg-gray-100 rounded-full overflow-hidden">
                <div
                  className={`h-full rounded-full transition-all duration-1000 ${
                    isHot
                      ? 'bg-gradient-to-r from-red-400 to-red-500'
                      : availPct <= 50
                        ? 'bg-gradient-to-r from-amber-400 to-orange-400'
                        : 'bg-gradient-to-r from-emerald-400 to-teal-400'
                  }`}
                  style={{ width: `${availPct}%` }}
                />
              </div>
            </div>
          )}

          {/* Price and CTA */}
          <div className="flex items-center justify-between mt-4 pt-4 border-t border-gray-100">
            <div>
              {lowestPrice !== null ? (
                <>
                  <span className="text-xs text-gray-400 block">Starting from</span>
                  <span className="text-2xl font-extrabold bg-gradient-to-r from-purple-600 to-pink-600 bg-clip-text text-transparent">
                    ${lowestPrice.toFixed(2)}
                  </span>
                </>
              ) : (
                <span className="text-sm text-gray-400">Price TBA</span>
              )}
            </div>
            <div className="flex items-center gap-1.5 text-sm font-semibold text-purple-600 group-hover:text-purple-800 transition-colors">
              {isSoldOut ? 'View Details' : 'Get Tickets'}
              <ArrowRight className="h-4 w-4 group-hover:translate-x-1 transition-transform" />
            </div>
          </div>
        </div>
      </div>
    </Link>
  );
}
