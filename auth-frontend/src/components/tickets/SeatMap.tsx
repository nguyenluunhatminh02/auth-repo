import { useTicketStore } from '@/stores/ticketStore';
import { cn } from '@/lib/utils';
import type { SeatInfo, SeatStatus } from '@/types/ticket.types';

const statusColors: Record<SeatStatus, string> = {
  AVAILABLE: 'bg-green-500 hover:bg-green-600 cursor-pointer',
  RESERVED: 'bg-amber-400 cursor-not-allowed',
  SOLD: 'bg-gray-400 cursor-not-allowed',
  BLOCKED: 'bg-gray-300 cursor-not-allowed',
};

interface SeatMapProps {
  eventId: string;
}

export function SeatMap({ eventId }: SeatMapProps) {
  const { seatMap, selectedSeats, toggleSeatSelection } = useTicketStore();

  if (!seatMap || seatMap.eventId !== eventId) {
    return <p className="text-muted-foreground text-center py-8">No seat map available</p>;
  }

  return (
    <div className="space-y-6">
      {/* Legend */}
      <div className="flex flex-wrap gap-4 justify-center text-xs">
        <LegendItem color="bg-green-500" label="Available" />
        <LegendItem color="bg-blue-500" label="Selected" />
        <LegendItem color="bg-amber-400" label="Reserved" />
        <LegendItem color="bg-gray-400" label="Sold" />
      </div>

      {/* Stage */}
      <div className="text-center">
        <div className="inline-block bg-gray-800 text-white text-sm font-medium px-12 py-2 rounded-t-xl">
          STAGE
        </div>
      </div>

      {/* Sections */}
      {seatMap.sections.map((section) => (
        <div key={section.section} className="space-y-2">
          <div className="flex items-center justify-between">
            <h4 className="text-sm font-medium">Section {section.section}</h4>
            <span className="text-xs text-muted-foreground">
              {section.availableCount} available
            </span>
          </div>
          <div className="flex flex-wrap gap-1">
            {section.seats.map((seat) => {
              const isSelected = selectedSeats.some((s) => s.id === seat.id);
              return (
                <SeatButton
                  key={seat.id}
                  seat={seat}
                  isSelected={isSelected}
                  onClick={() => {
                    if (seat.status === 'AVAILABLE') {
                      toggleSeatSelection(seat);
                    }
                  }}
                />
              );
            })}
          </div>
        </div>
      ))}

      {/* Selection summary */}
      {selectedSeats.length > 0 && (
        <div className="bg-blue-50 border border-blue-200 rounded-lg p-3 text-sm">
          <span className="font-medium">Selected: </span>
          {selectedSeats.map((s) =>
            `${s.section}-${s.rowName}${s.seatNumber}`
          ).join(', ')}
          <span className="ml-2 font-medium text-primary">
            (${selectedSeats.reduce((sum, s) => sum + s.price, 0).toFixed(2)})
          </span>
        </div>
      )}
    </div>
  );
}

function SeatButton({ seat, isSelected, onClick }: { seat: SeatInfo; isSelected: boolean; onClick: () => void }) {
  return (
    <button
      onClick={onClick}
      disabled={seat.status !== 'AVAILABLE'}
      title={`${seat.section}-${seat.rowName}${seat.seatNumber} · $${seat.price.toFixed(2)}`}
      className={cn(
        'w-7 h-7 rounded-sm text-[10px] font-medium text-white transition-all',
        isSelected ? 'bg-blue-500 ring-2 ring-blue-300 scale-110' : statusColors[seat.status]
      )}
    >
      {seat.seatNumber}
    </button>
  );
}

function LegendItem({ color, label }: { color: string; label: string }) {
  return (
    <div className="flex items-center gap-1">
      <div className={cn('w-4 h-4 rounded-sm', color)} />
      <span>{label}</span>
    </div>
  );
}
