import { Card, CardContent } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Badge } from '@/components/ui/Badge';
import { cn } from '@/lib/utils';
import type { TicketTier } from '@/types/ticket.types';

interface TierSelectorProps {
  tiers: TicketTier[];
  selectedTier: TicketTier | null;
  onSelect: (tier: TicketTier) => void;
  quantity: number;
  onQuantityChange: (qty: number) => void;
  maxPerUser: number;
}

export function TierSelector({
  tiers, selectedTier, onSelect, quantity, onQuantityChange, maxPerUser,
}: TierSelectorProps) {
  return (
    <Card>
      <CardContent className="p-4 space-y-3">
        <h3 className="font-semibold text-sm uppercase tracking-wide text-muted-foreground">
          Select Ticket Type
        </h3>
        {tiers
          .sort((a, b) => a.sortOrder - b.sortOrder)
          .map((tier) => {
            const isSelected = selectedTier?.id === tier.id;
            const isSoldOut = tier.availableQuantity <= 0;

            return (
              <button
                key={tier.id}
                disabled={isSoldOut}
                onClick={() => onSelect(tier)}
                className={cn(
                  'w-full text-left rounded-lg border p-3 transition-all',
                  isSelected
                    ? 'border-primary bg-primary/5 ring-1 ring-primary'
                    : 'border-border hover:border-primary/50',
                  isSoldOut && 'opacity-50 cursor-not-allowed'
                )}
              >
                <div className="flex justify-between items-start">
                  <div>
                    <span className="font-medium">{tier.name}</span>
                    {tier.description && (
                      <p className="text-xs text-muted-foreground mt-0.5">{tier.description}</p>
                    )}
                  </div>
                  <div className="text-right">
                    <div className="font-bold text-primary">${tier.price.toFixed(2)}</div>
                    {isSoldOut ? (
                      <Badge variant="destructive" className="text-xs">Sold Out</Badge>
                    ) : (
                      <span className="text-xs text-muted-foreground">
                        {tier.availableQuantity} left
                      </span>
                    )}
                  </div>
                </div>
              </button>
            );
          })}

        {/* Quantity selector */}
        {selectedTier && selectedTier.availableQuantity > 0 && (
          <div className="flex items-center justify-between pt-2 border-t">
            <span className="text-sm font-medium">Quantity</span>
            <div className="flex items-center gap-2">
              <Button
                variant="outline" size="icon"
                className="h-8 w-8"
                disabled={quantity <= 1}
                onClick={() => onQuantityChange(Math.max(1, quantity - 1))}
              >
                −
              </Button>
              <span className="w-8 text-center font-medium">{quantity}</span>
              <Button
                variant="outline" size="icon"
                className="h-8 w-8"
                disabled={quantity >= Math.min(
                  maxPerUser,
                  selectedTier.availableQuantity,
                  selectedTier.maxPerUser || maxPerUser
                )}
                onClick={() => onQuantityChange(quantity + 1)}
              >
                +
              </Button>
            </div>
          </div>
        )}
      </CardContent>
    </Card>
  );
}
