/** @type {import('next').NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  experimental: {
    outputFileTracingExcludes: {
      '**/*': [
        'node_modules/@swc/core-linux-x64-gnu',
        'node_modules/@swc/core-linux-x64-musl',
        'node_modules/@esbuild/linux-x64',
        'node_modules/lucide-react/dist/esm/icons/**/*',
      ],
    },
    optimizePackageImports: ['lucide-react'],
  },
}

module.exports = nextConfig