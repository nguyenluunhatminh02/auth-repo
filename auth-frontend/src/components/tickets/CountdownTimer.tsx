import { useEffect, useState } from 'react';

interface CountdownTimerProps {
  targetDate: string;
  label?: string;
  onExpire?: () => void;
}

export function CountdownTimer({ targetDate, label, onExpire }: CountdownTimerProps) {
  const [timeLeft, setTimeLeft] = useState(calculateTimeLeft(targetDate));

  useEffect(() => {
    const timer = setInterval(() => {
      const remaining = calculateTimeLeft(targetDate);
      setTimeLeft(remaining);
      if (remaining.total <= 0) {
        clearInterval(timer);
        onExpire?.();
      }
    }, 1000);
    return () => clearInterval(timer);
  }, [targetDate, onExpire]);

  if (timeLeft.total <= 0) {
    return <span className="text-red-600 font-bold text-lg">Expired</span>;
  }

  const isUrgent = timeLeft.total < 120; // Less than 2 minutes

  return (
    <div className="text-center">
      {label && <p className="text-sm text-muted-foreground mb-1">{label}</p>}
      <div className={`flex justify-center gap-2 ${isUrgent ? 'animate-pulse' : ''}`}>
        {timeLeft.hours > 0 && (
          <TimeBlock value={timeLeft.hours} label="HRS" urgent={isUrgent} />
        )}
        <TimeBlock value={timeLeft.minutes} label="MIN" urgent={isUrgent} />
        <TimeBlock value={timeLeft.seconds} label="SEC" urgent={isUrgent} />
      </div>
    </div>
  );
}

function TimeBlock({ value, label, urgent }: { value: number; label: string; urgent: boolean }) {
  return (
    <div className={`rounded-lg p-2 min-w-[56px] ${urgent ? 'bg-red-100' : 'bg-muted'}`}>
      <div className={`text-2xl font-bold tabular-nums ${urgent ? 'text-red-600' : 'text-foreground'}`}>
        {String(value).padStart(2, '0')}
      </div>
      <div className="text-[10px] text-muted-foreground">{label}</div>
    </div>
  );
}

function calculateTimeLeft(target: string) {
  const diff = Math.max(0, new Date(target).getTime() - Date.now());
  const total = Math.floor(diff / 1000);
  return {
    total,
    hours: Math.floor(total / 3600),
    minutes: Math.floor((total % 3600) / 60),
    seconds: total % 60,
  };
}
