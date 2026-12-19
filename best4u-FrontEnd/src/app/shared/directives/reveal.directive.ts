import { Directive, ElementRef, HostListener, OnDestroy, OnInit, inject, input } from '@angular/core';

/**
 * Fades an element up as it scrolls into view. `appReveal` takes the item's
 * index so a row of cards staggers. Content is always shown if the browser
 * has no IntersectionObserver.
 */
@Directive({ selector: '[appReveal]', standalone: true, host: { class: 'reveal' } })
export class Reveal implements OnInit, OnDestroy {
  readonly appReveal = input<number | string>(0);
  private readonly el = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private observer?: IntersectionObserver;

  ngOnInit(): void {
    const index = Math.min(Number(this.appReveal()) || 0, 8);
    this.el.style.setProperty('--reveal-i', String(index));
    if (typeof IntersectionObserver === 'undefined') {
      this.el.classList.add('reveal--in');
      return;
    }
    this.observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((e) => e.isIntersecting)) {
          this.el.classList.add('reveal--in');
          this.observer?.disconnect();
        }
      },
      { rootMargin: '0px 0px -40px 0px' },
    );
    this.observer.observe(this.el);
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
  }
}

/** Fades an image in once it has loaded (or failed, so a fallback is never left invisible). */
@Directive({ selector: 'img[appFade]', standalone: true, host: { class: 'img-fade' } })
export class FadeImage implements OnInit {
  private readonly img = inject<ElementRef<HTMLImageElement>>(ElementRef).nativeElement;

  ngOnInit(): void {
    if (this.img.complete && this.img.naturalWidth > 0) this.show();
  }

  @HostListener('load')
  @HostListener('error')
  show(): void {
    this.img.classList.add('img-fade--loaded');
  }
}
