import { useQuery } from '@tanstack/react-query';
import { Shield, Smartphone, KeyRound, User, Clock, CheckCircle, AlertCircle } from 'lucide-react';
import { Link } from 'react-router-dom';

import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { useAuthStore, selectUser } from '@/stores/authStore';
import { deviceApi } from '@/api/device.api';
import { mfaApi } from '@/api/mfa.api';

export function DashboardPage() {
  const user = useAuthStore(selectUser);

  const { data: devicesData } = useQuery({
    queryKey: ['devices'],
    queryFn: deviceApi.getDevices,
  });

  const { data: mfaStatusData } = useQuery({
    queryKey: ['mfa-status'],
    queryFn: mfaApi.getStatus,
  });

  const devices = devicesData?.data ?? [];
  const mfaEnabled = mfaStatusData?.data ?? user?.mfaEnabled ?? false;
  const activeDevices = devices.length;

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-bold">Dashboard</h1>
        <p className="text-muted-foreground">
          Welcome back, {user?.firstName}! Here's an overview of your account security.
        </p>
      </div>

      {/* Quick Stats */}
      <div className="grid gap-4 md:grid-cols-3">
        <Card>
          <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-2">
            <CardTitle className="text-sm font-medium">Account Status</CardTitle>
            <User className="h-4 w-4 text-muted-foreground" />
          </CardHeader>
          <CardContent>
            <div className="flex items-center gap-2">
              <CheckCircle className="h-5 w-5 text-green-500" />
              <span className="text-2xl font-bold">Active</span>
            </div>
            <p className="text-xs text-muted-foreground mt-1">
              Email verified
            </p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-2">
            <CardTitle className="text-sm font-medium">Two-Factor Auth</CardTitle>
            <Shield className="h-4 w-4 text-muted-foreground" />
          </CardHeader>
          <CardContent>
            <div className="flex items-center gap-2">
              {mfaEnabled ? (
                <>
                  <CheckCircle className="h-5 w-5 text-green-500" />
                  <span className="text-2xl font-bold">Enabled</span>
                </>
              ) : (
                <>
                  <AlertCircle className="h-5 w-5 text-yellow-500" />
                  <span className="text-2xl font-bold">Disabled</span>
                </>
              )}
            </div>
            <p className="text-xs text-muted-foreground mt-1">
              {mfaEnabled ? 'Your account is protected' : 'Enable for better security'}
            </p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-2">
            <CardTitle className="text-sm font-medium">Active Devices</CardTitle>
            <Smartphone className="h-4 w-4 text-muted-foreground" />
          </CardHeader>
          <CardContent>
            <div className="text-2xl font-bold">{activeDevices}</div>
            <p className="text-xs text-muted-foreground mt-1">
              Devices currently logged in
            </p>
          </CardContent>
        </Card>
      </div>

      {/* Quick Actions */}
      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
        <Link to="/security">
          <Card className="hover:bg-muted/50 transition-colors cursor-pointer">
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <KeyRound className="h-5 w-5" />
                Security Settings
              </CardTitle>
              <CardDescription>
                Manage your password and two-factor authentication
              </CardDescription>
            </CardHeader>
          </Card>
        </Link>

        <Link to="/devices">
          <Card className="hover:bg-muted/50 transition-colors cursor-pointer">
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Smartphone className="h-5 w-5" />
                Manage Devices
              </CardTitle>
              <CardDescription>
                View and manage your logged-in devices
              </CardDescription>
            </CardHeader>
          </Card>
        </Link>

        <Link to="/profile">
          <Card className="hover:bg-muted/50 transition-colors cursor-pointer">
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <User className="h-5 w-5" />
                Profile Settings
              </CardTitle>
              <CardDescription>
                Update your personal information
              </CardDescription>
            </CardHeader>
          </Card>
        </Link>
      </div>

      {/* Recent Devices */}
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <Clock className="h-5 w-5" />
            Recent Device Activity
          </CardTitle>
          <CardDescription>
            Your most recently active devices
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="space-y-4">
            {devices.slice(0, 3).map((device) => (
              <div
                key={device.id}
                className="flex items-center justify-between p-3 rounded-lg border"
              >
                <div className="flex items-center gap-3">
                  <Smartphone className="h-5 w-5 text-muted-foreground" />
                  <div>
                    <p className="font-medium">{device.deviceName}</p>
                    <p className="text-sm text-muted-foreground">
                      {device.browser} on {device.operatingSystem}
                    </p>
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  {device.currentDevice && (
                    <Badge variant="secondary">Current</Badge>
                  )}
                  {device.trusted && (
                    <Badge variant="success">Trusted</Badge>
                  )}
                </div>
              </div>
            ))}
            {devices.length === 0 && (
              <p className="text-sm text-muted-foreground text-center py-4">
                No device activity found
              </p>
            )}
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
