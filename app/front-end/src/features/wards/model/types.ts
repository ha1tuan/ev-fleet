// Theo contracts/openapi.yaml.

/** Một xã, phường của Hà Nội. */
export type Ward = { id: string; name: string }

export type WardPage = { items: Ward[]; page: number; page_size: number; total: number }
