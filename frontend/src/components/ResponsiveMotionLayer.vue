<template>
  <div class="responsive-motion-layer" :data-motion-size="motionSize" aria-hidden="true">
    <span class="motion-lattice" />
    <span class="motion-ribbon ribbon-a" />
    <span class="motion-ribbon ribbon-b" />
    <span class="motion-rail rail-a" />
    <span class="motion-rail rail-b" />
  </div>
</template>

<script setup>
defineProps({
  motionSize: {
    type: String,
    default: 'wide'
  }
});
</script>

<style scoped>
.responsive-motion-layer {
  position: fixed;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
  opacity: 0.72;
}

.responsive-motion-layer::before,
.responsive-motion-layer::after,
.motion-lattice,
.motion-ribbon,
.motion-rail {
  position: absolute;
  content: "";
  pointer-events: none;
}

.motion-lattice {
  inset: -12%;
  background:
    linear-gradient(90deg, rgba(84, 184, 242, 0.08) 1px, transparent 1px),
    linear-gradient(0deg, rgba(77, 67, 142, 0.052) 1px, transparent 1px);
  background-size: 42px 42px;
  mask-image: linear-gradient(180deg, transparent 0%, #000 18%, #000 78%, transparent 100%);
  opacity: 0.48;
  animation: lattice-drift 18s linear infinite;
}

.responsive-motion-layer::before {
  right: 0;
  left: 244px;
  top: 96px;
  height: 1px;
  background: linear-gradient(90deg, transparent, rgba(84, 184, 242, 0.42), rgba(25, 191, 117, 0.28), transparent);
  animation: header-current 5.8s ease-in-out infinite;
}

.responsive-motion-layer::after {
  top: 0;
  bottom: 0;
  left: 244px;
  width: 1px;
  background: linear-gradient(180deg, transparent, rgba(84, 184, 242, 0.2), transparent);
}

.motion-ribbon {
  left: 244px;
  width: calc(100vw - 244px);
  height: 150px;
  border-block: 1px solid rgba(84, 184, 242, 0.12);
  background:
    linear-gradient(90deg, transparent, rgba(84, 184, 242, 0.1), transparent),
    repeating-linear-gradient(112deg, transparent 0 28px, rgba(25, 191, 117, 0.08) 28px 29px);
  clip-path: polygon(0 48%, 100% 14%, 100% 56%, 0 86%);
  opacity: 0.42;
}

.ribbon-a {
  top: 18vh;
  animation: ribbon-glide-a 12s ease-in-out infinite;
}

.ribbon-b {
  bottom: 10vh;
  clip-path: polygon(0 22%, 100% 58%, 100% 88%, 0 54%);
  opacity: 0.28;
  animation: ribbon-glide-b 14s ease-in-out infinite;
}

.motion-rail {
  width: 220px;
  height: 220px;
  border: 1px solid rgba(84, 184, 242, 0.14);
  opacity: 0.44;
  background:
    linear-gradient(90deg, rgba(84, 184, 242, 0.1) 1px, transparent 1px) 0 0 / 24px 24px,
    linear-gradient(0deg, rgba(77, 67, 142, 0.08) 1px, transparent 1px) 0 0 / 24px 24px;
}

.rail-a {
  top: 128px;
  right: 6vw;
  clip-path: polygon(0 0, 100% 0, 100% 38%, 38% 38%, 38% 100%, 0 100%);
  animation: rail-breathe 8s ease-in-out infinite;
}

.rail-b {
  right: 18vw;
  bottom: 58px;
  clip-path: polygon(0 0, 62% 0, 62% 62%, 100% 62%, 100% 100%, 0 100%);
  opacity: 0.3;
  animation: rail-breathe 9s ease-in-out infinite reverse;
}

.responsive-motion-layer[data-motion-size="tablet"] {
  opacity: 0.52;
}

.responsive-motion-layer[data-motion-size="tablet"] .motion-lattice {
  background-size: 48px 48px;
}

.responsive-motion-layer[data-motion-size="compact"] {
  opacity: 0.36;
}

.responsive-motion-layer[data-motion-size="compact"]::before,
.responsive-motion-layer[data-motion-size="compact"]::after {
  left: 72px;
}

.responsive-motion-layer[data-motion-size="compact"] .motion-lattice {
  inset: -18%;
  background-size: 56px 56px;
  animation-duration: 26s;
  opacity: 0.32;
}

.responsive-motion-layer[data-motion-size="compact"] .motion-ribbon {
  left: 72px;
  width: calc(100vw - 72px);
  height: 96px;
  opacity: 0.22;
}

.responsive-motion-layer[data-motion-size="compact"] .ribbon-b,
.responsive-motion-layer[data-motion-size="compact"] .motion-rail {
  display: none;
}

@media (prefers-reduced-motion: reduce) {
  .motion-lattice,
  .motion-ribbon,
  .motion-rail,
  .responsive-motion-layer::before {
    animation: none !important;
  }
}

@keyframes lattice-drift {
  from {
    transform: translate3d(0, 0, 0);
  }
  to {
    transform: translate3d(-42px, 42px, 0);
  }
}

@keyframes header-current {
  0%,
  100% {
    opacity: 0.28;
    transform: scaleX(0.82);
  }
  50% {
    opacity: 0.72;
    transform: scaleX(1);
  }
}

@keyframes ribbon-glide-a {
  0%,
  100% {
    transform: translate3d(-2%, 0, 0);
  }
  50% {
    transform: translate3d(2%, 10px, 0);
  }
}

@keyframes ribbon-glide-b {
  0%,
  100% {
    transform: translate3d(2%, 0, 0);
  }
  50% {
    transform: translate3d(-2%, -12px, 0);
  }
}

@keyframes rail-breathe {
  0%,
  100% {
    transform: translateY(0);
    opacity: 0.28;
  }
  50% {
    transform: translateY(12px);
    opacity: 0.48;
  }
}
</style>
