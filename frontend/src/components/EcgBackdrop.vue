<template>
  <div :class="['ecg-backdrop', variantClass]" aria-hidden="true">
    <span class="ecg-backdrop__halo" />
    <span class="ecg-backdrop__scanner" />
    <svg class="ecg-backdrop__wave" viewBox="0 0 760 180" preserveAspectRatio="none">
      <defs>
        <linearGradient :id="gradientId" x1="0" x2="1" y1="0" y2="0">
          <stop offset="0%" stop-color="rgb(84, 184, 242)" stop-opacity="0" />
          <stop offset="30%" stop-color="rgb(84, 184, 242)" stop-opacity="0.62" />
          <stop offset="58%" stop-color="rgb(25, 191, 117)" stop-opacity="0.82" />
          <stop offset="78%" stop-color="rgb(84, 184, 242)" stop-opacity="0.5" />
          <stop offset="100%" stop-color="rgb(138, 102, 220)" stop-opacity="0" />
        </linearGradient>
      </defs>
      <path
        class="ecg-backdrop__track"
        d="M0 104 H92 L112 104 L126 82 L148 128 L174 36 L206 104 H304 L324 104 L340 88 L358 118 L386 68 L414 104 H526 L548 104 L562 76 L584 132 L614 48 L646 104 H760"
      />
      <path
        class="ecg-backdrop__pulse"
        :stroke="`url(#${gradientId})`"
        d="M0 104 H92 L112 104 L126 82 L148 128 L174 36 L206 104 H304 L324 104 L340 88 L358 118 L386 68 L414 104 H526 L548 104 L562 76 L584 132 L614 48 L646 104 H760"
      />
    </svg>
  </div>
</template>

<script setup>
const props = defineProps({
  variant: {
    type: String,
    default: 'corner'
  }
});

const variantClass = `ecg-backdrop--${props.variant}`;
const gradientId = `ecgPulseGradient-${props.variant}-${Math.random().toString(36).slice(2, 9)}`;
</script>

<style scoped>
.ecg-backdrop {
  position: absolute;
  top: var(--ecg-top, 12px);
  right: var(--ecg-right, 12px);
  z-index: 0;
  width: var(--ecg-width, clamp(112px, 14vw, 166px));
  height: var(--ecg-height, 68px);
  overflow: hidden;
  border-radius: 0 18px 0 28px;
  pointer-events: none;
  opacity: var(--ecg-opacity, 0.72);
  background:
    linear-gradient(135deg, rgba(255, 255, 255, 0.48), transparent 58%),
    repeating-linear-gradient(90deg, rgba(84, 184, 242, 0.16) 0 1px, transparent 1px 22px),
    repeating-linear-gradient(0deg, rgba(77, 67, 142, 0.1) 0 1px, transparent 1px 22px);
  box-shadow: inset 0 1px 0 rgba(84, 184, 242, 0.22), inset -1px 0 0 rgba(25, 191, 117, 0.18);
  -webkit-mask-image: linear-gradient(135deg, #000 0%, #000 64%, transparent 100%);
  mask-image: linear-gradient(135deg, #000 0%, #000 64%, transparent 100%);
}

.ecg-backdrop__halo,
.ecg-backdrop__scanner {
  position: absolute;
  content: "";
  pointer-events: none;
}

.ecg-backdrop__halo {
  top: -18%;
  right: -10%;
  width: 76%;
  height: 140%;
  border-radius: 50%;
  background:
    radial-gradient(circle, rgba(84, 184, 242, 0.34), transparent 58%),
    radial-gradient(circle at 68% 42%, rgba(25, 191, 117, 0.26), transparent 42%);
  filter: blur(2px);
  animation: ecg-breathe 4.6s ease-in-out infinite;
}

.ecg-backdrop__scanner {
  top: 12%;
  bottom: 12%;
  left: -24%;
  width: 28%;
  border-radius: 999px;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.76), transparent);
  transform: skewX(-12deg);
  animation: ecg-scan 5.2s ease-in-out infinite;
}

.ecg-backdrop__wave {
  position: absolute;
  right: -18%;
  bottom: 10%;
  width: 128%;
  height: 68%;
  opacity: 1;
}

.ecg-backdrop__track,
.ecg-backdrop__pulse {
  fill: none;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.ecg-backdrop__track {
  stroke: rgba(84, 184, 242, 0.3);
  stroke-width: 4;
}

.ecg-backdrop__pulse {
  stroke-width: 5.4;
  stroke-dasharray: 116 760;
  stroke-dashoffset: 760;
  filter: drop-shadow(0 0 12px rgba(25, 191, 117, 0.38));
  animation: ecg-run 4.8s linear infinite;
}

.ecg-backdrop--quiet {
  opacity: var(--ecg-opacity, 0.56);
}

@media (max-width: 760px) {
  .ecg-backdrop {
    width: var(--ecg-width, 104px);
    height: var(--ecg-height, 52px);
    opacity: var(--ecg-opacity, 0.54);
    -webkit-mask-image: linear-gradient(135deg, #000 0%, #000 58%, transparent 100%);
    mask-image: linear-gradient(135deg, #000 0%, #000 58%, transparent 100%);
  }

  .ecg-backdrop__wave {
    right: -24%;
    width: 142%;
    height: 72%;
  }

  .ecg-backdrop__scanner {
    display: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .ecg-backdrop__halo,
  .ecg-backdrop__scanner,
  .ecg-backdrop__pulse {
    animation: none !important;
  }
}

@keyframes ecg-run {
  to {
    stroke-dashoffset: -88;
  }
}

@keyframes ecg-scan {
  0%,
  100% {
    opacity: 0;
    transform: translateX(0) skewX(-12deg);
  }
  18%,
  62% {
    opacity: 0.74;
  }
  72% {
    opacity: 0;
    transform: translateX(520%) skewX(-12deg);
  }
}

@keyframes ecg-breathe {
  0%,
  100% {
    opacity: 0.52;
    transform: scale(0.98);
  }
  50% {
    opacity: 0.86;
    transform: scale(1.04);
  }
}
</style>
