import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { eventsApi } from '@/api/ticket.api';
import type { CreateEventRequest, CreateTicketTierRequest, EventResponse, EventCategory } from '@/types/ticket.types';
import { Plus, Eye, Rocket, ShoppingBag, ChevronDown, ChevronUp, Loader2, Calendar, MapPin, Music } from 'lucide-react';
import toast from 'react-hot-toast';

const EVENT_CATEGORIES: EventCategory[] = ['CONCERT', 'FESTIVAL', 'SPORTS', 'THEATER', 'COMEDY', 'OTHER'];

export default function AdminEventsPage() {
  const queryClient = useQueryClient();
  const [showCreateForm, setShowCreateForm] = useState(false);
  const [expandedEvent, setExpandedEvent] = useState<string | null>(null);
  const [tierForm, setTierForm] = useState<Record<string, boolean>>({});

  // Fetch all events (admin sees all including DRAFT)
  const { data: eventsPage, isLoading } = useQuery({
    queryKey: ['admin-events'],
    queryFn: () => eventsApi.list(0, 100),
  });

  const events = eventsPage?.content ?? [];

  // Create event mutation
  const createEventMutation = useMutation({
    mutationFn: (data: CreateEventRequest) => eventsApi.create(data),
    onSuccess: () => {
      toast.success('Event created successfully!');
      queryClient.invalidateQueries({ queryKey: ['admin-events'] });
      setShowCreateForm(false);
    },
    onError: (err: any) => {
      toast.error(err?.response?.data?.message || 'Failed to create event');
    },
  });

  // Add tier mutation
  const addTierMutation = useMutation({
    mutationFn: ({ eventId, data }: { eventId: string; data: CreateTicketTierRequest }) =>
      eventsApi.addTier(eventId, data),
    onSuccess: (_, vars) => {
      toast.success('Ticket tier added!');
      queryClient.invalidateQueries({ queryKey: ['admin-events'] });
      setTierForm((prev) => ({ ...prev, [vars.eventId]: false }));
    },
    onError: (err: any) => {
      toast.error(err?.response?.data?.message || 'Failed to add tier');
    },
  });

  // Publish mutation
  const publishMutation = useMutation({
    mutationFn: (eventId: string) => eventsApi.publish(eventId),
    onSuccess: () => {
      toast.success('Event published!');
      queryClient.invalidateQueries({ queryKey: ['admin-events'] });
    },
    onError: (err: any) => {
      toast.error(err?.response?.data?.message || 'Failed to publish');
    },
  });

  // Open sales mutation
  const openSalesMutation = useMutation({
    mutationFn: (eventId: string) => eventsApi.openSales(eventId),
    onSuccess: () => {
      toast.success('Sales opened!');
      queryClient.invalidateQueries({ queryKey: ['admin-events'] });
    },
    onError: (err: any) => {
      toast.error(err?.response?.data?.message || 'Failed to open sales');
    },
  });

  const handleCreateEvent = (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    const data: CreateEventRequest = {
      name: form.get('name') as string,
      description: form.get('description') as string,
      venueId: form.get('venueId') as string,
      artistName: form.get('artistName') as string,
      category: form.get('category') as EventCategory,
      eventDate: new Date(form.get('eventDate') as string).toISOString(),
      totalTickets: parseInt(form.get('totalTickets') as string) || 1000,
      maxTicketsPerUser: parseInt(form.get('maxTicketsPerUser') as string) || 4,
      queueEnabled: form.get('queueEnabled') === 'on',
    };
    createEventMutation.mutate(data);
  };

  const handleAddTier = (eventId: string, e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    const data: CreateTicketTierRequest = {
      name: form.get('tierName') as string,
      description: form.get('tierDescription') as string,
      price: parseFloat(form.get('tierPrice') as string),
      currency: 'USD',
      totalQuantity: parseInt(form.get('tierQuantity') as string),
      maxPerUser: parseInt(form.get('tierMaxPerUser') as string) || 4,
      sortOrder: parseInt(form.get('tierSortOrder') as string) || 0,
    };
    addTierMutation.mutate({ eventId, data });
  };

  const getStatusBadge = (status: string) => {
    const styles: Record<string, string> = {
      DRAFT: 'bg-gray-500/20 text-gray-300 border-gray-500/30',
      PUBLISHED: 'bg-blue-500/20 text-blue-300 border-blue-500/30',
      ON_SALE: 'bg-green-500/20 text-green-300 border-green-500/30',
      SOLD_OUT: 'bg-red-500/20 text-red-300 border-red-500/30',
      CANCELLED: 'bg-red-500/20 text-red-400 border-red-500/30',
      COMPLETED: 'bg-purple-500/20 text-purple-300 border-purple-500/30',
    };
    return (
      <span className={`px-2 py-0.5 rounded-full text-xs font-medium border ${styles[status] || styles.DRAFT}`}>
        {status.replace('_', ' ')}
      </span>
    );
  };

  return (
    <div className="max-w-6xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-3xl font-bold bg-gradient-to-r from-purple-400 to-pink-400 bg-clip-text text-transparent">
            Event Management
          </h1>
          <p className="text-gray-400 mt-1">Create and manage your events</p>
        </div>
        <button
          onClick={() => setShowCreateForm(!showCreateForm)}
          className="flex items-center gap-2 px-4 py-2 bg-purple-600 hover:bg-purple-700 text-white rounded-lg transition-colors"
        >
          <Plus className="w-4 h-4" />
          Create Event
        </button>
      </div>

      {/* Create Event Form */}
      {showCreateForm && (
        <div className="glass-card p-6 rounded-xl border border-purple-500/30">
          <h2 className="text-xl font-semibold text-white mb-4">Create New Event</h2>
          <form onSubmit={handleCreateEvent} className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label className="block text-sm text-gray-300 mb-1">Event Name *</label>
              <input name="name" required className="w-full px-3 py-2 bg-white/5 border border-white/10 rounded-lg text-white placeholder-gray-500 focus:border-purple-500 focus:outline-none" placeholder="Taylor Swift | The Eras Tour" />
            </div>
            <div>
              <label className="block text-sm text-gray-300 mb-1">Artist Name</label>
              <input name="artistName" className="w-full px-3 py-2 bg-white/5 border border-white/10 rounded-lg text-white placeholder-gray-500 focus:border-purple-500 focus:outline-none" placeholder="Taylor Swift" />
            </div>
            <div className="md:col-span-2">
              <label className="block text-sm text-gray-300 mb-1">Description</label>
              <textarea name="description" rows={3} className="w-full px-3 py-2 bg-white/5 border border-white/10 rounded-lg text-white placeholder-gray-500 focus:border-purple-500 focus:outline-none" placeholder="Event description..." />
            </div>
            <div>
              <label className="block text-sm text-gray-300 mb-1">Venue ID *</label>
              <input name="venueId" required className="w-full px-3 py-2 bg-white/5 border border-white/10 rounded-lg text-white placeholder-gray-500 focus:border-purple-500 focus:outline-none" placeholder="UUID of venue" />
            </div>
            <div>
              <label className="block text-sm text-gray-300 mb-1">Category *</label>
              <select name="category" required className="w-full px-3 py-2 bg-white/5 border border-white/10 rounded-lg text-white focus:border-purple-500 focus:outline-none">
                {EVENT_CATEGORIES.map((cat) => (
                  <option key={cat} value={cat} className="bg-gray-800">{cat}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-sm text-gray-300 mb-1">Event Date *</label>
              <input name="eventDate" type="datetime-local" required className="w-full px-3 py-2 bg-white/5 border border-white/10 rounded-lg text-white focus:border-purple-500 focus:outline-none" />
            </div>
            <div>
              <label className="block text-sm text-gray-300 mb-1">Total Tickets *</label>
              <input name="totalTickets" type="number" defaultValue={1000} required className="w-full px-3 py-2 bg-white/5 border border-white/10 rounded-lg text-white focus:border-purple-500 focus:outline-none" />
            </div>
            <div>
              <label className="block text-sm text-gray-300 mb-1">Max Tickets Per User</label>
              <input name="maxTicketsPerUser" type="number" defaultValue={4} className="w-full px-3 py-2 bg-white/5 border border-white/10 rounded-lg text-white focus:border-purple-500 focus:outline-none" />
            </div>
            <div className="flex items-center gap-2">
              <input name="queueEnabled" type="checkbox" id="queueEnabled" defaultChecked className="accent-purple-500" />
              <label htmlFor="queueEnabled" className="text-sm text-gray-300">Enable Virtual Queue</label>
            </div>
            <div className="md:col-span-2 flex gap-3 justify-end">
              <button type="button" onClick={() => setShowCreateForm(false)} className="px-4 py-2 text-gray-400 hover:text-white transition-colors">
                Cancel
              </button>
              <button type="submit" disabled={createEventMutation.isPending} className="flex items-center gap-2 px-6 py-2 bg-purple-600 hover:bg-purple-700 disabled:opacity-50 text-white rounded-lg transition-colors">
                {createEventMutation.isPending && <Loader2 className="w-4 h-4 animate-spin" />}
                Create Event
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Events List */}
      {isLoading ? (
        <div className="flex justify-center py-12">
          <Loader2 className="w-8 h-8 animate-spin text-purple-400" />
        </div>
      ) : events.length === 0 ? (
        <div className="text-center py-12 text-gray-400">
          <Music className="w-12 h-12 mx-auto mb-4 opacity-50" />
          <p>No events yet. Create your first event!</p>
        </div>
      ) : (
        <div className="space-y-4">
          {events.map((event: EventResponse) => (
            <div key={event.id} className="glass-card rounded-xl border border-white/10 overflow-hidden">
              {/* Event Header */}
              <div
                className="p-5 cursor-pointer hover:bg-white/5 transition-colors"
                onClick={() => setExpandedEvent(expandedEvent === event.id ? null : event.id)}
              >
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-4">
                    <div className="w-12 h-12 rounded-lg bg-gradient-to-br from-purple-500 to-pink-500 flex items-center justify-center">
                      <Music className="w-6 h-6 text-white" />
                    </div>
                    <div>
                      <h3 className="text-lg font-semibold text-white">{event.name}</h3>
                      <div className="flex items-center gap-3 text-sm text-gray-400 mt-1">
                        {event.artistName && (
                          <span className="flex items-center gap-1">
                            <Music className="w-3 h-3" /> {event.artistName}
                          </span>
                        )}
                        <span className="flex items-center gap-1">
                          <Calendar className="w-3 h-3" />
                          {new Date(event.eventDate).toLocaleDateString()}
                        </span>
                        {event.venue && (
                          <span className="flex items-center gap-1">
                            <MapPin className="w-3 h-3" /> {event.venue.name}
                          </span>
                        )}
                      </div>
                    </div>
                  </div>
                  <div className="flex items-center gap-3">
                    {getStatusBadge(event.status)}
                    <span className="text-sm text-gray-400">
                      {event.availableTickets}/{event.totalTickets} tickets
                    </span>
                    {expandedEvent === event.id ? (
                      <ChevronUp className="w-5 h-5 text-gray-400" />
                    ) : (
                      <ChevronDown className="w-5 h-5 text-gray-400" />
                    )}
                  </div>
                </div>
              </div>

              {/* Expanded Details */}
              {expandedEvent === event.id && (
                <div className="border-t border-white/10 p-5 space-y-4">
                  {/* Actions */}
                  <div className="flex gap-3 flex-wrap">
                    {event.status === 'DRAFT' && (
                      <button
                        onClick={() => publishMutation.mutate(event.id)}
                        disabled={publishMutation.isPending}
                        className="flex items-center gap-2 px-4 py-2 bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white rounded-lg text-sm transition-colors"
                      >
                        {publishMutation.isPending ? <Loader2 className="w-4 h-4 animate-spin" /> : <Eye className="w-4 h-4" />}
                        Publish Event
                      </button>
                    )}
                    {event.status === 'PUBLISHED' && (
                      <button
                        onClick={() => openSalesMutation.mutate(event.id)}
                        disabled={openSalesMutation.isPending}
                        className="flex items-center gap-2 px-4 py-2 bg-green-600 hover:bg-green-700 disabled:opacity-50 text-white rounded-lg text-sm transition-colors"
                      >
                        {openSalesMutation.isPending ? <Loader2 className="w-4 h-4 animate-spin" /> : <ShoppingBag className="w-4 h-4" />}
                        Open Sales
                      </button>
                    )}
                    <button
                      onClick={() => setTierForm((prev) => ({ ...prev, [event.id]: !prev[event.id] }))}
                      className="flex items-center gap-2 px-4 py-2 bg-purple-600/50 hover:bg-purple-600 text-white rounded-lg text-sm transition-colors"
                    >
                      <Plus className="w-4 h-4" />
                      Add Ticket Tier
                    </button>
                    <a
                      href={`/events/${event.id}`}
                      className="flex items-center gap-2 px-4 py-2 bg-white/5 hover:bg-white/10 text-gray-300 rounded-lg text-sm transition-colors"
                    >
                      <Rocket className="w-4 h-4" />
                      View Public Page
                    </a>
                  </div>

                  {/* Ticket Tiers */}
                  {event.ticketTiers && event.ticketTiers.length > 0 && (
                    <div>
                      <h4 className="text-sm font-medium text-gray-300 mb-2">Ticket Tiers</h4>
                      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                        {event.ticketTiers.map((tier) => (
                          <div key={tier.id} className="p-3 bg-white/5 rounded-lg border border-white/10">
                            <div className="flex items-center justify-between">
                              <span className="font-medium text-white">{tier.name}</span>
                              <span className="text-purple-400 font-semibold">${tier.price}</span>
                            </div>
                            <p className="text-xs text-gray-400 mt-1">
                              {tier.availableQuantity}/{tier.totalQuantity} available
                            </p>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* Add Tier Form */}
                  {tierForm[event.id] && (
                    <form onSubmit={(e) => handleAddTier(event.id, e)} className="p-4 bg-white/5 rounded-lg border border-purple-500/20 space-y-3">
                      <h4 className="text-sm font-medium text-white">New Ticket Tier</h4>
                      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                        <div>
                          <label className="block text-xs text-gray-400 mb-1">Tier Name *</label>
                          <input name="tierName" required className="w-full px-2 py-1.5 bg-white/5 border border-white/10 rounded text-white text-sm focus:border-purple-500 focus:outline-none" placeholder="VIP" />
                        </div>
                        <div>
                          <label className="block text-xs text-gray-400 mb-1">Price ($) *</label>
                          <input name="tierPrice" type="number" step="0.01" required className="w-full px-2 py-1.5 bg-white/5 border border-white/10 rounded text-white text-sm focus:border-purple-500 focus:outline-none" placeholder="99.99" />
                        </div>
                        <div>
                          <label className="block text-xs text-gray-400 mb-1">Quantity *</label>
                          <input name="tierQuantity" type="number" required className="w-full px-2 py-1.5 bg-white/5 border border-white/10 rounded text-white text-sm focus:border-purple-500 focus:outline-none" placeholder="500" />
                        </div>
                        <div>
                          <label className="block text-xs text-gray-400 mb-1">Max Per User</label>
                          <input name="tierMaxPerUser" type="number" defaultValue={4} className="w-full px-2 py-1.5 bg-white/5 border border-white/10 rounded text-white text-sm focus:border-purple-500 focus:outline-none" />
                        </div>
                      </div>
                      <div className="grid grid-cols-2 gap-3">
                        <div>
                          <label className="block text-xs text-gray-400 mb-1">Description</label>
                          <input name="tierDescription" className="w-full px-2 py-1.5 bg-white/5 border border-white/10 rounded text-white text-sm focus:border-purple-500 focus:outline-none" placeholder="Front row access, meet & greet" />
                        </div>
                        <div>
                          <label className="block text-xs text-gray-400 mb-1">Sort Order</label>
                          <input name="tierSortOrder" type="number" defaultValue={0} className="w-full px-2 py-1.5 bg-white/5 border border-white/10 rounded text-white text-sm focus:border-purple-500 focus:outline-none" />
                        </div>
                      </div>
                      <div className="flex gap-2 justify-end">
                        <button type="button" onClick={() => setTierForm((prev) => ({ ...prev, [event.id]: false }))} className="px-3 py-1.5 text-sm text-gray-400 hover:text-white transition-colors">
                          Cancel
                        </button>
                        <button type="submit" disabled={addTierMutation.isPending} className="flex items-center gap-1 px-4 py-1.5 bg-purple-600 hover:bg-purple-700 disabled:opacity-50 text-white rounded text-sm transition-colors">
                          {addTierMutation.isPending && <Loader2 className="w-3 h-3 animate-spin" />}
                          Add Tier
                        </button>
                      </div>
                    </form>
                  )}

                  {/* Event Details */}
                  <div className="grid grid-cols-2 md:grid-cols-4 gap-3 text-sm">
                    <div className="p-3 bg-white/5 rounded-lg">
                      <span className="text-gray-400">Category</span>
                      <p className="text-white font-medium">{event.category}</p>
                    </div>
                    <div className="p-3 bg-white/5 rounded-lg">
                      <span className="text-gray-400">Queue</span>
                      <p className="text-white font-medium">{event.queueEnabled ? 'Enabled' : 'Disabled'}</p>
                    </div>
                    <div className="p-3 bg-white/5 rounded-lg">
                      <span className="text-gray-400">Created</span>
                      <p className="text-white font-medium">{new Date(event.createdAt).toLocaleDateString()}</p>
                    </div>
                    <div className="p-3 bg-white/5 rounded-lg">
                      <span className="text-gray-400">Event Date</span>
                      <p className="text-white font-medium">{new Date(event.eventDate).toLocaleString()}</p>
                    </div>
                  </div>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
