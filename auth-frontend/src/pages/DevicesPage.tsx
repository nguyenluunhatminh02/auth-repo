import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { Smartphone, Trash2, Shield, ShieldCheck, Loader2 } from 'lucide-react';
import toast from 'react-hot-toast';

import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Badge } from '@/components/ui/Badge';
import { Separator } from '@/components/ui/Separator';
import { deviceApi } from '@/api/device.api';
import { useDeviceId } from '@/hooks/useDeviceId';

export function DevicesPage() {
  const queryClient = useQueryClient();
  useDeviceId(); // Hook for consistency but deviceId not needed here

  const { data: devicesData, isLoading } = useQuery({
    queryKey: ['devices'],
    queryFn: deviceApi.getDevices,
  });

  const revokeDeviceMutation = useMutation({
    mutationFn: deviceApi.revokeDevice,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['devices'] });
      toast.success('Device logged out successfully');
    },
    onError: (error: { message?: string }) => {
      toast.error(error.message || 'Failed to log out device');
    },
  });

  const revokeOthersMutation = useMutation({
    mutationFn: deviceApi.revokeOtherDevices,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['devices'] });
      toast.success('All other devices logged out successfully');
    },
    onError: (error: { message?: string }) => {
      toast.error(error.message || 'Failed to log out other devices');
    },
  });

  const trustDeviceMutation = useMutation({
    mutationFn: deviceApi.trustDevice,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['devices'] });
      toast.success('Device marked as trusted');
    },
    onError: (error: { message?: string }) => {
      toast.error(error.message || 'Failed to trust device');
    },
  });

  const devices = devicesData?.data ?? [];
  const otherDevices = devices.filter((d) => !d.currentDevice);

  const formatDate = (dateString: string) => {
    const date = new Date(dateString);
    return date.toLocaleDateString(undefined, {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    });
  };

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-bold">Devices</h1>
        <p className="text-muted-foreground">
          Manage your logged-in devices and sessions
        </p>
      </div>

      {isLoading ? (
        <div className="flex items-center justify-center py-12">
          <Loader2 className="h-8 w-8 animate-spin text-primary" />
        </div>
      ) : (
        <>
          {/* Current Device */}
          <Card>
            <CardHeader>
              <CardTitle>Current Device</CardTitle>
              <CardDescription>
                This is the device you're currently using
              </CardDescription>
            </CardHeader>
            <CardContent>
              {devices.filter((d) => d.currentDevice).map((device) => (
                <div
                  key={device.id}
                  className="flex items-center justify-between p-4 rounded-lg border bg-muted/50"
                >
                  <div className="flex items-center gap-4">
                    <div className="p-3 rounded-full bg-primary/10">
                      <Smartphone className="h-6 w-6 text-primary" />
                    </div>
                    <div>
                      <p className="font-medium">{device.deviceName}</p>
                      <p className="text-sm text-muted-foreground">
                        {device.browser} {device.browserVersion} on {device.operatingSystem}
                      </p>
                      <p className="text-xs text-muted-foreground mt-1">
                        Last active: {formatDate(device.lastActiveAt)}
                        {device.ipAddress && ` • ${device.ipAddress}`}
                        {device.location && ` • ${device.location}`}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <Badge variant="secondary">Current</Badge>
                    {device.trusted && <Badge variant="success">Trusted</Badge>}
                  </div>
                </div>
              ))}
            </CardContent>
          </Card>

          {/* Other Devices */}
          <Card>
            <CardHeader className="flex flex-row items-center justify-between">
              <div>
                <CardTitle>Other Devices</CardTitle>
                <CardDescription>
                  Devices that have accessed your account
                </CardDescription>
              </div>
              {otherDevices.length > 0 && (
                <Button
                  variant="destructive"
                  size="sm"
                  onClick={() => revokeOthersMutation.mutate()}
                  disabled={revokeOthersMutation.isPending}
                >
                  {revokeOthersMutation.isPending && (
                    <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                  )}
                  Log Out All
                </Button>
              )}
            </CardHeader>
            <CardContent>
              {otherDevices.length === 0 ? (
                <p className="text-sm text-muted-foreground text-center py-8">
                  No other devices are currently logged in
                </p>
              ) : (
                <div className="space-y-4">
                  {otherDevices.map((device, index) => (
                    <div key={device.id}>
                      {index > 0 && <Separator className="my-4" />}
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-4">
                          <div className="p-3 rounded-full bg-muted">
                            <Smartphone className="h-5 w-5 text-muted-foreground" />
                          </div>
                          <div>
                            <p className="font-medium">{device.deviceName}</p>
                            <p className="text-sm text-muted-foreground">
                              {device.browser} {device.browserVersion} on {device.operatingSystem}
                            </p>
                            <p className="text-xs text-muted-foreground mt-1">
                              Last active: {formatDate(device.lastActiveAt)}
                              {device.ipAddress && ` • ${device.ipAddress}`}
                              {device.location && ` • ${device.location}`}
                            </p>
                          </div>
                        </div>
                        <div className="flex items-center gap-2">
                          {device.trusted ? (
                            <Badge variant="success">Trusted</Badge>
                          ) : (
                            <Button
                              variant="ghost"
                              size="sm"
                              onClick={() => trustDeviceMutation.mutate(device.deviceId)}
                              disabled={trustDeviceMutation.isPending}
                              title="Mark as trusted"
                            >
                              {trustDeviceMutation.isPending ? (
                                <Loader2 className="h-4 w-4 animate-spin" />
                              ) : (
                                <Shield className="h-4 w-4" />
                              )}
                            </Button>
                          )}
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => revokeDeviceMutation.mutate(device.deviceId)}
                            disabled={revokeDeviceMutation.isPending}
                            title="Log out this device"
                            className="text-destructive hover:text-destructive"
                          >
                            {revokeDeviceMutation.isPending ? (
                              <Loader2 className="h-4 w-4 animate-spin" />
                            ) : (
                              <Trash2 className="h-4 w-4" />
                            )}
                          </Button>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>

          {/* Security Tips */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <ShieldCheck className="h-5 w-5" />
                Security Tips
              </CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm text-muted-foreground">
              <p>• Mark devices you use regularly as "Trusted" to reduce authentication prompts.</p>
              <p>• Log out from devices you no longer use or don't recognize.</p>
              <p>• If you see any unfamiliar devices, change your password immediately.</p>
            </CardContent>
          </Card>
        </>
      )}
    </div>
  );
}
