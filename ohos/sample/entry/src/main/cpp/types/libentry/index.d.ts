export const invoke: (
  op: string,
  region: string,
  endpoint: string,
  bucket: string,
  key: string,
  accessKeyId: string,
  accessKeySecret: string,
  securityToken: string,
  body: string,
  prefix: string,
  filePath: string,
  partSize: string,
  concurrency: string
) => string;
