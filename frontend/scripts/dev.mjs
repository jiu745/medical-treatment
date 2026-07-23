import fs from 'node:fs';
import { spawn } from 'node:child_process';
import net from 'node:net';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const rootDir = path.resolve(path.dirname(__filename), '..');
const viteBin = path.join(rootDir, 'node_modules', 'vite', 'bin', 'vite.js');
const springBootDir = path.join(rootDir, 'springboot-backend');
const springBootJar = path.join(springBootDir, 'target', 'medical-insurance-springboot-1.0.0.jar');
const backendPort = Number(process.env.SERVER_PORT || process.env.PORT || 3001);
const frontendPort = Number(process.env.VITE_PORT || 5173);
const processes = [];

function isPortInUse(port) {
  const hosts = ['127.0.0.1', '::1', 'localhost'];
  return Promise.any(hosts.map((host) => new Promise((resolve, reject) => {
    const socket = net.createConnection({ port, host });
    socket.setTimeout(500);
    socket.once('connect', () => {
      socket.destroy();
      resolve(true);
    });
    socket.once('timeout', () => {
      socket.destroy();
      reject(new Error('timeout'));
    });
    socket.once('error', reject);
  }))).catch(() => false);
}

function run(label, command, args, options = {}) {
  const child = spawn(command, args, {
    cwd: options.cwd || rootDir,
    env: { ...process.env, ...(options.env || {}) },
    stdio: 'inherit',
    shell: false
  });
  child.on('error', (error) => {
    console.error(`${label} 启动失败：${error.message}`);
    stop();
    process.exit(1);
  });
  child.on('exit', (code) => {
    if (code && code !== 0) console.error(`${label} 已退出，退出码：${code}`);
  });
  processes.push(child);
}

function runSpringBootBackend() {
  if (fs.existsSync(springBootJar)) {
    const args = ['-jar', springBootJar];
    if (backendPort !== 3001) args.push(`--server.port=${backendPort}`);
    run('Spring Boot 后端服务', 'java', args, { cwd: springBootDir });
    return;
  }

  const mavenCommand = process.platform === 'win32' ? 'mvn.cmd' : 'mvn';
  run('Spring Boot 后端服务', mavenCommand, ['spring-boot:run'], {
    cwd: springBootDir,
    env: { SERVER_PORT: String(backendPort) }
  });
}

function stop() {
  for (const child of processes) {
    if (!child.killed) child.kill();
  }
}

if (await isPortInUse(backendPort)) {
  console.log(`后端端口 ${backendPort} 已有服务运行，跳过重复启动后端。`);
} else {
  runSpringBootBackend();
}

if (await isPortInUse(frontendPort)) {
  console.log(`前端端口 ${frontendPort} 已有服务运行，跳过重复启动前端。`);
} else {
  run('前端服务', process.execPath, [viteBin, '--host', '0.0.0.0', '--port', String(frontendPort)]);
}

if (!processes.length) {
  console.log(`前后端服务已在运行：前端 http://localhost:${frontendPort}，后端 http://localhost:${backendPort}`);
}

process.on('SIGINT', () => {
  stop();
  process.exit(0);
});

process.on('SIGTERM', () => {
  stop();
  process.exit(0);
});
