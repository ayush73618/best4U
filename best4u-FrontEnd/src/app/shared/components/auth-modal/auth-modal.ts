import { Component, inject, signal } from "@angular/core";
import { Router } from "@angular/router";
import { finalize } from "rxjs";
import { AuthService, LoginResult } from "../../../core/auth/auth.service";
import { AuthModalService } from "../../../core/auth/auth-modal.service";
import { FADE_IN } from "../../../animations";

@Component({
  selector: "app-auth-modal",
  standalone: true,
  templateUrl: "./auth-modal.html",
  styleUrl: "./auth-modal.scss",
  animations: [FADE_IN],
})
export class AuthModal {
  protected readonly modalService = inject(AuthModalService);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly loginEmail = signal("");
  protected readonly loginPassword = signal("");

  protected readonly firstName = signal("");
  protected readonly lastName = signal("");
  protected readonly registerEmail = signal("");
  protected readonly registerPassword = signal("");
  protected readonly mobileNumber = signal("");

  // Second step: set once the password step succeeds and a code was emailed.
  protected readonly challenge = signal<{ id: string; email: string } | null>(null);
  protected readonly code = signal("");
  protected readonly resendIn = signal(0);
  private resendTimer?: ReturnType<typeof setInterval>;

  protected readonly errorMessage = signal<string | null>(null);
  protected readonly loading = signal(false);

  protected close(): void {
    this.modalService.close();
    this.leaveCodeStep();
    this.errorMessage.set(null);
    this.loading.set(false);
  }

  protected goForgotPassword(): void {
    this.close();
    this.router.navigateByUrl('/auth/forgot-password');
  }

  protected onBackdropClick(): void {
    this.close();
  }

  protected switchMode(mode: "login" | "register"): void {
    this.modalService.switchMode(mode);
    this.errorMessage.set(null);
  }

  protected onLoginEmailInput(v: string) {
    this.loginEmail.set(v);
  }
  protected onLoginPasswordInput(v: string) {
    this.loginPassword.set(v);
  }
  protected onFirstNameInput(v: string) {
    this.firstName.set(v);
  }
  protected onLastNameInput(v: string) {
    this.lastName.set(v);
  }
  protected onRegisterEmailInput(v: string) {
    this.registerEmail.set(v);
  }
  protected onRegisterPasswordInput(v: string) {
    this.registerPassword.set(v);
  }
  protected onMobileInput(v: string) {
    this.mobileNumber.set(v);
  }

  protected submitLogin(): void {
    if (!this.loginEmail() || !this.loginPassword()) {
      this.errorMessage.set("Enter your email and password.");
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);

    this.authService
      .login({ email: this.loginEmail(), password: this.loginPassword() })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (res) => this.afterPasswordStep(res.data),
        error: (err) => this.errorMessage.set(err.message),
      });
  }

  protected submitRegister(): void {
    if (
      !this.firstName() ||
      !this.lastName() ||
      !this.registerEmail() ||
      !this.registerPassword()
    ) {
      this.errorMessage.set("Please fill in all required fields.");
      return;
    }
    if (this.registerPassword().length < 8) {
      this.errorMessage.set("Password must be at least 8 characters.");
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);

    this.authService
      .register({
        firstName: this.firstName(),
        lastName: this.lastName(),
        email: this.registerEmail(),
        password: this.registerPassword(),
        mobileNumber: this.mobileNumber() || undefined,
      })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (res) => this.afterPasswordStep(res.data),
        error: (err) => this.errorMessage.set(err.message),
      });
  }

  private afterPasswordStep(result: LoginResult): void {
    if (result.requires2fa && result.challengeId) {
      this.challenge.set({ id: result.challengeId, email: result.maskedEmail ?? "your email" });
      this.code.set("");
      this.startResendTimer();
      return;
    }
    this.onAuthSuccess();
  }

  protected onCodeInput(value: string): void {
    this.code.set(value.replace(/\D/g, "").slice(0, 6));
  }

  protected submitCode(): void {
    const challenge = this.challenge();
    if (!challenge) return;
    if (this.code().length !== 6) {
      this.errorMessage.set("Enter the 6-digit code.");
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);
    this.authService
      .verifyCode(challenge.id, this.code())
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.leaveCodeStep();
          this.onAuthSuccess();
        },
        error: (err) => {
          this.errorMessage.set(err.message);
          this.code.set("");
        },
      });
  }

  protected resendCode(): void {
    const challenge = this.challenge();
    if (!challenge || this.resendIn() > 0) return;
    this.errorMessage.set(null);
    this.authService.resendCode(challenge.id).subscribe({
      next: () => this.startResendTimer(),
      error: (err) => this.errorMessage.set(err.message),
    });
  }

  protected backFromCode(): void {
    this.leaveCodeStep();
    this.errorMessage.set(null);
  }

  private startResendTimer(): void {
    clearInterval(this.resendTimer);
    this.resendIn.set(30);
    this.resendTimer = setInterval(() => {
      this.resendIn.update((n) => Math.max(0, n - 1));
      if (this.resendIn() === 0) clearInterval(this.resendTimer);
    }, 1000);
  }

  private leaveCodeStep(): void {
    clearInterval(this.resendTimer);
    this.challenge.set(null);
    this.code.set("");
    this.resendIn.set(0);
  }

  private onAuthSuccess(): void {
    const user = this.authService.currentUser();
    // Read redirectTo BEFORE close() — close() may clear it
    const redirectTo = this.modalService.redirectTo();
    this.modalService.close();
    // The modal outlives the login, so clear typed credentials and any
    // old error instead of leaving them for the next time it opens.
    this.resetFields();
    this.errorMessage.set(null);

    if (!user) return;

    if (user.roles.includes("ADMIN")) {
      this.router.navigateByUrl("/admin");
      return;
    }

    if (user.sellerStatus === "APPROVED") {
      this.router.navigateByUrl("/seller");
      return;
    }

    // Only navigate if there's a real destination to go to.
    // If the user opened the modal on the page they want to be
    // on already, don't re-render it unnecessarily.
    if (redirectTo && redirectTo !== this.router.url) {
      this.router.navigateByUrl(redirectTo);
    }
  }

  private resetFields(): void {
    this.loginEmail.set("");
    this.loginPassword.set("");
    this.firstName.set("");
    this.lastName.set("");
    this.registerEmail.set("");
    this.registerPassword.set("");
    this.mobileNumber.set("");
  }
}
