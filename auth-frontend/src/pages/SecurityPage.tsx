import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Shield, KeyRound, Eye, EyeOff, Loader2, ShieldCheck, ShieldOff, Copy, Check } from 'lucide-react';
import { QRCodeSVG } from 'qrcode.react';
import toast from 'react-hot-toast';

import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Label } from '@/components/ui/Label';
import { Separator } from '@/components/ui/Separator';
import { Badge } from '@/components/ui/Badge';
import { mfaApi } from '@/api/mfa.api';
import { authApi } from '@/api/auth.api';
import { changePasswordSchema, mfaSetupConfirmSchema, type ChangePasswordFormData, type MfaSetupConfirmFormData } from '@/lib/validations';
import { useAuthStore, selectUser } from '@/stores/authStore';

export function SecurityPage() {
  const queryClient = useQueryClient();
  const user = useAuthStore(selectUser);
  const updateUser = useAuthStore((state) => state.updateUser);

  const [showCurrentPassword, setShowCurrentPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [mfaSetupData, setMfaSetupData] = useState<{ secret: string; qrCodeUrl: string; backupCodes: string[] } | null>(null);
  const [copiedCode, setCopiedCode] = useState<string | null>(null);

  const { data: mfaStatusData, isLoading: mfaStatusLoading } = useQuery({
    queryKey: ['mfa-status'],
    queryFn: mfaApi.getStatus,
  });

  const mfaEnabled = mfaStatusData?.data ?? user?.mfaEnabled ?? false;

  // Password change form
  const passwordForm = useForm<ChangePasswordFormData>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: {
      currentPassword: '',
      newPassword: '',
      confirmPassword: '',
    },
  });

  const changePasswordMutation = useMutation({
    mutationFn: authApi.changePassword,
    onSuccess: () => {
      toast.success('Password changed successfully');
      passwordForm.reset();
    },
    onError: (error: { message?: string }) => {
      toast.error(error.message || 'Failed to change password');
    },
  });

  // MFA setup form
  const mfaForm = useForm<MfaSetupConfirmFormData>({
    resolver: zodResolver(mfaSetupConfirmSchema),
    defaultValues: {
      totpCode: '',
    },
  });

  const setupMfaMutation = useMutation({
    mutationFn: mfaApi.setup,
    onSuccess: (response) => {
      if (response.data) {
        setMfaSetupData(response.data);
      }
    },
    onError: (error: { message?: string }) => {
      toast.error(error.message || 'Failed to setup MFA');
    },
  });

  const confirmMfaMutation = useMutation({
    mutationFn: mfaApi.confirmSetup,
    onSuccess: () => {
      toast.success('MFA enabled successfully');
      setMfaSetupData(null);
      mfaForm.reset();
      queryClient.invalidateQueries({ queryKey: ['mfa-status'] });
      updateUser({ mfaEnabled: true });
    },
    onError: (error: { message?: string }) => {
      toast.error(error.message || 'Invalid TOTP code');
    },
  });

  const disableMfaMutation = useMutation({
    mutationFn: mfaApi.disable,
    onSuccess: () => {
      toast.success('MFA disabled successfully');
      queryClient.invalidateQueries({ queryKey: ['mfa-status'] });
      updateUser({ mfaEnabled: false });
    },
    onError: (error: { message?: string }) => {
      toast.error(error.message || 'Failed to disable MFA');
    },
  });

  const handlePasswordChange = (data: ChangePasswordFormData) => {
    changePasswordMutation.mutate(data);
  };

  const handleMfaConfirm = (data: MfaSetupConfirmFormData) => {
    if (mfaSetupData) {
      confirmMfaMutation.mutate({
        totpCode: data.totpCode,
        secret: mfaSetupData.secret,
      });
    }
  };

  const copyToClipboard = (code: string) => {
    navigator.clipboard.writeText(code);
    setCopiedCode(code);
    setTimeout(() => setCopiedCode(null), 2000);
  };

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-bold">Security Settings</h1>
        <p className="text-muted-foreground">
          Manage your password and two-factor authentication
        </p>
      </div>

      {/* Password Change */}
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <KeyRound className="h-5 w-5" />
            Change Password
          </CardTitle>
          <CardDescription>
            Update your password to keep your account secure
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={passwordForm.handleSubmit(handlePasswordChange)} className="space-y-4 max-w-md">
            <div className="space-y-2">
              <Label htmlFor="currentPassword">Current Password</Label>
              <div className="relative">
                <Input
                  id="currentPassword"
                  type={showCurrentPassword ? 'text' : 'password'}
                  {...passwordForm.register('currentPassword')}
                />
                <button
                  type="button"
                  onClick={() => setShowCurrentPassword(!showCurrentPassword)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
                >
                  {showCurrentPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
              {passwordForm.formState.errors.currentPassword && (
                <p className="text-sm text-destructive">{passwordForm.formState.errors.currentPassword.message}</p>
              )}
            </div>

            <div className="space-y-2">
              <Label htmlFor="newPassword">New Password</Label>
              <div className="relative">
                <Input
                  id="newPassword"
                  type={showNewPassword ? 'text' : 'password'}
                  {...passwordForm.register('newPassword')}
                />
                <button
                  type="button"
                  onClick={() => setShowNewPassword(!showNewPassword)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
                >
                  {showNewPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
              {passwordForm.formState.errors.newPassword && (
                <p className="text-sm text-destructive">{passwordForm.formState.errors.newPassword.message}</p>
              )}
            </div>

            <div className="space-y-2">
              <Label htmlFor="confirmPassword">Confirm New Password</Label>
              <div className="relative">
                <Input
                  id="confirmPassword"
                  type={showConfirmPassword ? 'text' : 'password'}
                  {...passwordForm.register('confirmPassword')}
                />
                <button
                  type="button"
                  onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
                >
                  {showConfirmPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
              {passwordForm.formState.errors.confirmPassword && (
                <p className="text-sm text-destructive">{passwordForm.formState.errors.confirmPassword.message}</p>
              )}
            </div>

            <Button type="submit" disabled={changePasswordMutation.isPending}>
              {changePasswordMutation.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
              Update Password
            </Button>
          </form>
        </CardContent>
      </Card>

      {/* MFA Settings */}
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <Shield className="h-5 w-5" />
            Two-Factor Authentication
            {mfaEnabled ? (
              <Badge variant="success">Enabled</Badge>
            ) : (
              <Badge variant="secondary">Disabled</Badge>
            )}
          </CardTitle>
          <CardDescription>
            Add an extra layer of security to your account using a TOTP authenticator app
          </CardDescription>
        </CardHeader>
        <CardContent>
          {mfaStatusLoading ? (
            <div className="flex items-center gap-2">
              <Loader2 className="h-4 w-4 animate-spin" />
              <span className="text-sm text-muted-foreground">Loading...</span>
            </div>
          ) : mfaEnabled ? (
            <div className="space-y-4">
              <div className="flex items-center gap-3 p-4 rounded-lg bg-green-50 dark:bg-green-950 border border-green-200 dark:border-green-800">
                <ShieldCheck className="h-6 w-6 text-green-600" />
                <div>
                  <p className="font-medium text-green-900 dark:text-green-100">MFA is enabled</p>
                  <p className="text-sm text-green-700 dark:text-green-300">
                    Your account is protected with two-factor authentication
                  </p>
                </div>
              </div>
              <Button
                variant="destructive"
                onClick={() => disableMfaMutation.mutate()}
                disabled={disableMfaMutation.isPending}
              >
                {disableMfaMutation.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
                <ShieldOff className="mr-2 h-4 w-4" />
                Disable MFA
              </Button>
            </div>
          ) : mfaSetupData ? (
            <div className="space-y-6">
              <div className="grid md:grid-cols-2 gap-6">
                <div>
                  <h4 className="font-medium mb-2">1. Scan QR Code</h4>
                  <p className="text-sm text-muted-foreground mb-4">
                    Scan this QR code with your authenticator app (Google Authenticator, Authy, etc.)
                  </p>
                  <div className="p-4 bg-white rounded-lg inline-block">
                    <QRCodeSVG value={mfaSetupData.qrCodeUrl} size={180} />
                  </div>
                </div>
                <div>
                  <h4 className="font-medium mb-2">2. Enter Verification Code</h4>
                  <p className="text-sm text-muted-foreground mb-4">
                    Enter the 6-digit code from your authenticator app
                  </p>
                  <form onSubmit={mfaForm.handleSubmit(handleMfaConfirm)} className="space-y-4">
                    <div className="space-y-2">
                      <Input
                        type="text"
                        inputMode="numeric"
                        pattern="[0-9]*"
                        maxLength={6}
                        placeholder="000000"
                        className="text-center text-2xl tracking-widest max-w-[200px]"
                        {...mfaForm.register('totpCode')}
                      />
                      {mfaForm.formState.errors.totpCode && (
                        <p className="text-sm text-destructive">{mfaForm.formState.errors.totpCode.message}</p>
                      )}
                    </div>
                    <Button type="submit" disabled={confirmMfaMutation.isPending}>
                      {confirmMfaMutation.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
                      Verify and Enable
                    </Button>
                  </form>
                </div>
              </div>

              <Separator />

              <div>
                <h4 className="font-medium mb-2">Backup Codes</h4>
                <p className="text-sm text-muted-foreground mb-4">
                  Save these backup codes in a safe place. You can use them to access your account if you lose your authenticator device.
                </p>
                <div className="grid grid-cols-2 md:grid-cols-4 gap-2">
                  {mfaSetupData.backupCodes.map((code) => (
                    <button
                      key={code}
                      onClick={() => copyToClipboard(code)}
                      className="flex items-center justify-between p-2 rounded-lg border bg-muted font-mono text-sm hover:bg-muted/80"
                    >
                      {code}
                      {copiedCode === code ? (
                        <Check className="h-4 w-4 text-green-500" />
                      ) : (
                        <Copy className="h-4 w-4 text-muted-foreground" />
                      )}
                    </button>
                  ))}
                </div>
              </div>

              <div className="flex gap-2">
                <Button variant="outline" onClick={() => setMfaSetupData(null)}>
                  Cancel
                </Button>
              </div>
            </div>
          ) : (
            <div className="space-y-4">
              <p className="text-sm text-muted-foreground">
                Two-factor authentication adds an extra layer of security to your account by requiring a code from your phone in addition to your password.
              </p>
              <Button onClick={() => setupMfaMutation.mutate()} disabled={setupMfaMutation.isPending}>
                {setupMfaMutation.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
                <ShieldCheck className="mr-2 h-4 w-4" />
                Enable MFA
              </Button>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
