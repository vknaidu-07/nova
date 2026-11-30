import gsap from 'gsap';
import {ScrollTrigger} from 'gsap/ScrollTrigger';

const steps = [
  {title: 'A little setup. A whole new way to play.', description: 'Install the Android app on your phone and the Windows companion on your PC. You need both.', status: 'Both apps. Ready when you are.'},
  {title: 'Two devices. The same Wi-Fi.', description: 'Connect your phone and Windows PC to the same Wi-Fi network. No USB cable is needed for normal use.', status: 'One network. Both devices connected.'},
  {title: 'One scan brings them together.', description: 'Open Connect in NOVA on your phone, then scan the QR invitation displayed by your Windows companion.', status: 'Scan the PC invitation with your phone.'},
  {title: 'Your PC. Your permission.', description: "Approve the phone's pairing request in the Windows companion. You decide which device can connect.", status: 'Approve your phone on the PC.'},
  {title: 'Connected. Now make your move.', description: "Choose a layout on your phone, enable input on the PC, then focus your game. You're ready to play.", status: 'Phone to PC. You’re in control.'},
];

/** A single reversible playhead owns the screens, shared network and step rail. */
export function createSetupStory() {
  const root = document.querySelector<HTMLElement>('#setup')!;
  const svg = root.querySelector<SVGSVGElement>('.setup-illustration')!;
  const select = (selector: string) => root.querySelector<SVGElement>(selector)!;
  const buttons = [...root.querySelectorAll<HTMLButtonElement>('[data-step]')];
  const title = root.querySelector<HTMLElement>('#setup-current-title')!;
  const description = root.querySelector<HTMLElement>('#setup-description')!;
  const status = root.querySelector<HTMLElement>('.setup-scene-status span')!;
  const progress = root.querySelector<HTMLElement>('.setup-rail-fill')!;
  const screens = [0, 1, 2, 3, 4].map(i => [...root.querySelectorAll<SVGElement>(`[data-setup-screen="${i}"]`)]);
  const state = {progress: 0};
  let context: gsap.Context | undefined;
  let media: gsap.MatchMedia | undefined;
  let timeline: gsap.core.Timeline | undefined;
  let active = -1;
  let reduced = false;
  let mounted = true;

  const sync = () => {
    const p = state.progress;
    progress.style.transform = `scaleX(${p / 4})`;
    const next = Math.min(4, Math.max(0, Math.floor(p + .45)));
    if (next === active) return;
    active = next;
    root.dataset.setupStep = String(next);
    title.textContent = steps[next].title;
    description.textContent = steps[next].description;
    status.textContent = steps[next].status;
    svg.setAttribute('aria-label', [
      'NOVA installed on an Android phone and Windows laptop.',
      'The phone and laptop are both connected to the same Wi-Fi router.',
      'The phone scans the QR invitation on the laptop. Both remain on the same Wi-Fi.',
      'The laptop shows a prominent approval request for the phone. The shared network stays connected.',
      'The phone is a landscape controller sending input to the laptop, with both devices still on the same Wi-Fi.',
    ][next]);
    buttons.forEach((button, i) => {
      button.setAttribute('aria-pressed', String(i === next));
      if (i === next) button.setAttribute('aria-current', 'step');
      else button.removeAttribute('aria-current');
      button.closest('li')!.classList.toggle('is-complete', i < next);
    });
  };

  const rebuild = (reduce: boolean) => {
    reduced = reduce;
    media?.revert();
    context?.revert();
    timeline = undefined;
    root.classList.remove('is-scroll-story');
    state.progress = 0;
    active = -1;
    context = gsap.context(() => {
      // All large surfaces animate transforms/opacity; only two small SVG links draw their strokes.
      gsap.set(screens.flat(), {opacity: 0});
      gsap.set(screens[0], {opacity: 1});
      gsap.set('[data-setup-network], .setup-stream, .setup-pair-check', {opacity: 0});
      gsap.set('.setup-network-path', {strokeDasharray: 1, strokeDashoffset: 1});
      gsap.set('.setup-phone-tilt', {rotation: -8, transformOrigin: '50% 50%'});
      gsap.set('.setup-phone-position', {x: 0, y: 0});
      gsap.set('.setup-laptop-tilt', {rotation: -1.5, transformOrigin: '50% 50%'});
      gsap.set('.setup-scan-line', {y: 0, opacity: 0});
      gsap.set('.setup-pair-cursor', {x: 35, y: 22, opacity: 0});
      gsap.set('.setup-install-fill', {scaleX: .18, transformOrigin: 'left center'});

      timeline = gsap.timeline({id: 'nova-setup-frames', paused: true, defaults: {lazy: false}});
      timeline.to(state, {progress: 4, duration: 4, ease: 'none', onUpdate: sync}, 0);
      timeline.to('.setup-install-fill', {scaleX: 1, duration: .32, ease: 'power2.out'}, .02);
      for (let i = 1; i < 5; i++) {
        timeline.to(screens[i - 1], {opacity: 0, duration: .18, ease: 'none'}, i - .46)
          .fromTo(screens[i], {opacity: 0}, {opacity: 1, duration: .2, ease: 'none'}, i - .32);
      }
      timeline.fromTo('[data-setup-network]', {opacity: 0, y: -10}, {opacity: 1, y: 0, duration: .32, ease: 'power2.out'}, .52)
        .to('.setup-network-path', {strokeDashoffset: 0, duration: .32, stagger: .06, ease: 'power1.inOut'}, .56)
        .to('.setup-phone-tilt', {rotation: 0, duration: .45, ease: 'power2.inOut'}, .52)
        .to('.setup-laptop-tilt', {rotation: 0, duration: .45, ease: 'power2.inOut'}, .52)
        .to('.setup-phone-position', {x: 28, y: -6, duration: .5, ease: 'power2.inOut'}, 1.52)
        .to('.setup-phone-tilt', {rotation: 7, duration: .5, ease: 'power2.inOut'}, 1.52)
        .to('.setup-scan-line', {opacity: 1, duration: .08}, 1.72)
        .to('.setup-scan-line', {y: 94, duration: .48, ease: 'none'}, 1.76)
        .to('.setup-scan-line', {opacity: 0, duration: .12}, 2.24)
        .to('.setup-phone-position', {x: 0, y: 0, duration: .4, ease: 'power2.inOut'}, 2.48)
        .to('.setup-phone-tilt', {rotation: 0, duration: .4, ease: 'power2.inOut'}, 2.48)
        .to('.setup-pair-cursor', {opacity: 1, x: 0, y: 0, duration: .32, ease: 'power2.out'}, 2.72)
        .to('.setup-approve-button', {scale: .96, transformOrigin: 'center', duration: .08}, 3.04)
        .to('.setup-approve-button', {scale: 1, duration: .12}, 3.12)
        .fromTo('.setup-pair-check', {opacity: 0, scale: .65, transformOrigin: 'center'}, {opacity: 1, scale: 1, duration: .22, ease: 'power2.out'}, 3.17)
        .to('.setup-phone-tilt', {rotation: 90, duration: .6, ease: 'power2.inOut'}, 3.38)
        .to('.setup-phone-position', {x: 12, y: -3, duration: .6, ease: 'power2.inOut'}, 3.38)
        .to(select('.setup-network-phone'), {attr: {d: 'M 442 100 C 330 100 250 140 222 212'}, duration: .6, ease: 'power2.inOut'}, 3.38)
        .to('.setup-phone-anchor', {attr: {cx: 222, cy: 212}, duration: .6, ease: 'power2.inOut'}, 3.38)
        .to('.setup-stream', {opacity: 1, duration: .25}, 3.62)
        .fromTo('.setup-input-packet', {x: 0}, {x: 58, duration: .22, stagger: .07, ease: 'none'}, 3.62)
        .fromTo('.setup-game-orb', {x: -35, y: 16}, {x: 25, y: -12, duration: .4, ease: 'power2.out'}, 3.58)
        .fromTo('.setup-game-stick', {x: 0, y: 0}, {x: 9, y: -6, duration: .4, ease: 'power2.out'}, 3.58);
      sync();

      if (!reduced) {
        media = gsap.matchMedia();
        media.add('(min-height: 640px)', () => {
          root.classList.add('is-scroll-story');
          const trigger = ScrollTrigger.create({
            id: 'nova-setup', trigger: root, start: 'top top', end: 'bottom bottom',
            animation: timeline, scrub: .18, invalidateOnRefresh: true,
          });
          return () => {trigger.kill(); root.classList.remove('is-scroll-story');};
        });
      }
    }, root);
  };

  const navigate = (event: Event) => {
    const button = event.currentTarget as HTMLButtonElement;
    const step = Number(button.dataset.step);
    const trigger = ScrollTrigger.getById('nova-setup');
    if (trigger) {
      window.scrollTo({top: trigger.start + (trigger.end - trigger.start) * step / 4, behavior: reduced ? 'instant' : 'smooth'});
    } else {
      // The same final frames remain available without pinning or decorative movement.
      timeline?.pause().time(step, false);
      sync();
    }
  };
  buttons.forEach(button => button.addEventListener('click', navigate));
  const refresh = () => {if (mounted) ScrollTrigger.refresh();};
  document.fonts.ready.then(refresh);

  return {
    rebuild,
    dispose() {
      mounted = false;
      media?.revert();
      context?.revert();
      buttons.forEach(button => button.removeEventListener('click', navigate));
    },
  };
}
