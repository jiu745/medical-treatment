import { onBeforeUnmount, onMounted, ref } from 'vue';

function motionSizeForWidth(width) {
  if (width <= 760) return 'compact';
  if (width <= 1180) return 'tablet';
  return 'wide';
}

export function useResponsiveMotion() {
  const motionSize = ref('wide');
  const reducedMotion = ref(false);
  let mediaQuery;
  let viewportFrame = 0;

  function applyViewportMotion() {
    const width = window.innerWidth || document.documentElement.clientWidth || 1440;
    const nextSize = motionSizeForWidth(width);
    motionSize.value = nextSize;

    const root = document.documentElement;
    const depth = nextSize === 'compact' ? 0.42 : nextSize === 'tablet' ? 0.72 : 1;
    root.dataset.motionSize = nextSize;
    root.style.setProperty('--viewport-ratio', String(Math.max(0.68, Math.min(1.16, width / 1440))));
    root.style.setProperty('--motion-depth', String(depth));
    root.style.setProperty('--motion-distance', nextSize === 'compact' ? '6px' : nextSize === 'tablet' ? '9px' : '13px');
    root.style.setProperty('--motion-duration', nextSize === 'compact' ? '220ms' : nextSize === 'tablet' ? '280ms' : '340ms');
  }

  function scheduleViewportMotion() {
    if (viewportFrame) cancelAnimationFrame(viewportFrame);
    viewportFrame = requestAnimationFrame(() => {
      viewportFrame = 0;
      applyViewportMotion();
    });
  }

  function syncReducedMotion() {
    reducedMotion.value = Boolean(mediaQuery?.matches);
    document.documentElement.dataset.motionReduced = reducedMotion.value ? 'true' : 'false';
  }

  onMounted(() => {
    applyViewportMotion();
    mediaQuery = window.matchMedia('(prefers-reduced-motion: reduce)');
    syncReducedMotion();

    window.addEventListener('resize', scheduleViewportMotion);
    mediaQuery.addEventListener?.('change', syncReducedMotion);
    mediaQuery.addListener?.(syncReducedMotion);
  });

  onBeforeUnmount(() => {
    window.removeEventListener('resize', scheduleViewportMotion);
    mediaQuery?.removeEventListener?.('change', syncReducedMotion);
    mediaQuery?.removeListener?.(syncReducedMotion);
    if (viewportFrame) cancelAnimationFrame(viewportFrame);
  });

  return {
    motionSize,
    reducedMotion
  };
}
