import * as crypto from "crypto";

export const MAX_IMAGE_BYTES = 1_048_576;
export const MAX_CAPTION_LENGTH = 500;

export interface LocationInput {
  latitude: number;
  longitude: number;
  accuracyMeters: number;
  capturedAtMillis: number;
  placeName?: string | null;
}

export interface PublishPostInput {
  operationId: string;
  postId: string;
  caption: string;
  objectPath: string;
  generation: string;
  mediaHash: string;
  payloadHash: string;
  location?: LocationInput | null;
}

export function sha256Hex(buffer: Buffer | string): string {
  return crypto.createHash("sha256").update(buffer).digest("hex");
}

export function canonicalPostPayloadHash(
  ownerUid: string,
  postId: string,
  caption: string,
  mediaHash: string,
  location?: LocationInput | null
): string {
  const locPart = location
    ? `${location.latitude.toFixed(6)},${location.longitude.toFixed(6)},${(location.placeName ?? "").trim()}`
    : "none";
  const canonical = `${ownerUid}|${postId}|${caption.trim()}|${mediaHash}|${locPart}`;
  return sha256Hex(Buffer.from(canonical, "utf8"));
}

/**
 * Verifies magic bytes of downloaded Storage buffer rather than trusting client-supplied MIME headers.
 */
export function detectVerifiedImageMime(bytes: Buffer): string | null {
  if (bytes.length < 12) {
    return null;
  }
  // JPEG: FF D8 FF
  if (bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff) {
    return "image/jpeg";
  }
  // PNG: 89 50 4E 47 0D 0A 1A 0A
  if (
    bytes[0] === 0x89 &&
    bytes[1] === 0x50 &&
    bytes[2] === 0x4e &&
    bytes[3] === 0x47
  ) {
    return "image/png";
  }
  // WEBP: RIFF .... WEBP
  if (
    bytes.subarray(0, 4).toString("ascii") === "RIFF" &&
    bytes.subarray(8, 12).toString("ascii") === "WEBP"
  ) {
    return "image/webp";
  }
  return null;
}

export function isNonEmptyId(value: unknown): value is string {
  return typeof value === "string" && value.trim().length > 0 && value.length <= 128 && !value.includes("/");
}
