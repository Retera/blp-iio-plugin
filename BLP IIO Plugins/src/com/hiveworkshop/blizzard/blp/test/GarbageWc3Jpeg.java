package com.hiveworkshop.blizzard.blp.test;

import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.Raster;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/* eslint-disable */

/* Copyright 2017 Mozilla Foundation
 *
 * Licensed under the Apache License, Version 2.0 (the 'License');
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an 'AS IS' BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// NOTICE: This file was edited to support loading JPEG data stored in BLP files, which use a non-standard RGBA pixel format.
// NOTICE2: It has been edited more to support modern building.
// NOTICE3: It has been ported to java and renamed "GarbageWc3Jpeg", originating from `jpg.js` at https://github.com/flowtsohg/mdx-m3-viewer/

/**
 * 
 */
public class GarbageWc3Jpeg {
	public static final byte[] dctZigZag = { 0, 1, 8, 16, 9, 2, 3, 10, 17, 24, 32, 25, 18, 11, 4, 5, 12, 19, 26, 33, 40,
			48, 41, 34, 27, 20, 13, 6, 7, 14, 21, 28, 35, 42, 49, 56, 57, 50, 43, 36, 29, 22, 15, 23, 30, 37, 44, 51,
			58, 59, 52, 45, 38, 31, 39, 46, 53, 60, 61, 54, 47, 55, 62, 63 };
	public static final int dctCos1 = 4017;
	public static final int dctSin1 = 799;
	public static final int dctCos3 = 3406;
	public static final int dctSin3 = 2276;
	public static final int dctCos6 = 1567;
	public static final int dctSin6 = 3784;
	public static final int dctSqrt2 = 5793;
	public static final int dctSqrt1d2 = 2896;

	private static final class BadList<T> extends ArrayList<T> {
		public T set(int index, T element) {
			while (size() <= index) {
				add(null);
			}
			return super.set(index, element);
		};
	}

	private static final class HuffmanCode {
		List<Object> children = new BadList<>();
		int index = 0;
	}

	public static List<Object> buildHuffmanTable(byte[] codeLengths, byte[] values) {
		int k = 0;
		ArrayDeque<HuffmanCode> code = new ArrayDeque<>();
		int i, j, length = 16;
		while (length > 0 && codeLengths[length - 1] == 0) {
			length--;
		}
		HuffmanCode p = new HuffmanCode(), q;
		code.add(p);
		for (i = 0; i < length; i++) {
			for (j = 0; j < codeLengths[i]; j++) {
				p = code.removeLast();
				p.children.set(p.index, values[k]);
				while (p.index > 0) {
					p = code.removeLast();
				}
				p.index++;
				code.addLast(p);
				while (code.size() <= i) {
					code.addLast(q = new HuffmanCode());
					p.children.set(p.index, q.children);
					p = q;
				}
				k++;
			}
			if (i + 1 < length) {
				code.addLast(q = new HuffmanCode());
				p.children.set(p.index, q.children);
				p = q;
			}
		}
		return code.getFirst().children;

	}

	private static final class Component {
		public int h;
		public int v;
		public int quantizationId;
		int[] quantizationTable;
		int[] blockData;
		int blocksPerLine;
		public List<Object> huffmanTableDC;
		public List<Object> huffmanTableAC;
		public int pred;
		public int blocksPerColumn;

		public Component(int h, int v, int quantizationId, int[] quantizationTable) {
			this.h = h;
			this.v = v;
			this.quantizationId = quantizationId;
			this.quantizationTable = quantizationTable;
		}
	}

	private static final class MainComponent {
		private int[] output;
		private int scaleX;
		private int scaleY;
		private int blocksPerLine;
		private int blocksPerColumn;

		public MainComponent(int[] output, int scaleX, int scaleY, int blocksPerLine, int blocksPerColumn) {
			this.output = output;
			this.scaleX = scaleX;
			this.scaleY = scaleY;
			this.blocksPerLine = blocksPerLine;
			this.blocksPerColumn = blocksPerColumn;
		}
	}

	public static int getBlockBufferOffset(Component component, int row, int col) {
		return 64 * ((component.blocksPerLine + 1) * row + col);
	}

	public static int getBlockBufferOffset(MainComponent component, int row, int col) {
		return 64 * ((component.blocksPerLine + 1) * row + col);
	}

	private static final class Frame {
		public List<Component> components = new BadList<>();
		public List<Integer> componentIds = new BadList<>();
		public int mcusPerLine;
		public boolean progressive;
		public int mcusPerColumn;
		public int samplesPerLine;
		public int scanLines;
		public int maxH;
		public int maxV;
		public boolean extended;
		public byte precision;

	}

	private static interface Decoder {
		void decode(Component component, int offset);
	}

	private static final class FileMarker {

		public String invalid;
		public int marker;
		public int offset;

		public FileMarker(String invalid, int marker, int offset) {
			this.invalid = invalid;
			this.marker = marker;
			this.offset = offset;
		}

	}

	private static final class DecodeScanner {
		private ByteBuffer data;
		private int offset;
		private Frame frame;
		private List<Component> components;
		private int resetInterval;
		private int spectralStart;
		private int spectralEnd;
		private int successivePrev;
		private int successive;
		private final int mcusPerLine;
		private final boolean progressive;
		private int startOffset;
		private byte bitsData;
		private int bitsCount;
		private int eobrun;
		private int successiveACState;
		private int successiveACNextValue;

		public DecodeScanner(ByteBuffer data, int offset, Frame frame, List<Component> components, int resetInterval,
				int spectralStart, int spectralEnd, int successivePrev, int successive) {
			this.data = data;
			this.offset = offset;
			this.frame = frame;
			this.components = components;
			this.resetInterval = resetInterval;
			this.spectralStart = spectralStart;
			this.spectralEnd = spectralEnd;
			this.successivePrev = successivePrev;
			this.successive = successive;
			this.mcusPerLine = frame.mcusPerLine;
			this.progressive = frame.progressive;
			this.startOffset = offset;
			this.bitsData = 0;
			this.bitsCount = 0;
			this.eobrun = 0;
			this.successiveACState = 0;
		}

		public byte readBit() {
			if (bitsCount > 0) {
				bitsCount--;
				return (byte) ((bitsData >> bitsCount) & 1);
			}
			bitsData = data.get(offset++);
			if ((bitsData & 0xFF) == 0xFF) {
				byte nextByte = data.get(offset++);
				if (nextByte != 0) {
					throw new JpegError(
							"unexpected marker: " + Integer.toHexString((bitsData & 0xFF) << 8 | (nextByte & 0xFF)));
				}
			}
			bitsCount = 7;
			return (byte) ((bitsData & 0xFF) >>> 7);
		}

		public short decodeHuffman(List<Object> tree) {
			Object node = tree;
			while (true) {
				node = ((List<Object>) node).get(readBit());
				if (node instanceof Number) {
					return (short)(((Number) node).byteValue() & 0xFF);
				}
				if (!(node instanceof List)) {
					throw new JpegError("invalid huffman sequence");
				}
			}
		}

		public int receive(int length) {
			int n = 0;
			while (length > 0) {
				n = (n << 1) | readBit();
				length--;
			}
			return n;
		}

		public int receiveAndExtend(int length) {
			if (length == 1) {
				return readBit() == 1 ? 1 : -1;
			}
			final var n = receive(length);
			if (n >= 1 << length - 1) {
				return n;
			}
			return n + (-1 << length) + 1;
		}

		public void decodeBaseline(Component component, int offset) {
			final var t = decodeHuffman(component.huffmanTableDC);
			final var diff = t == 0 ? 0 : receiveAndExtend(t);
			component.blockData[offset] = component.pred += diff;
			int k = 1;
			while (k < 64) {
				final var rs = decodeHuffman(component.huffmanTableAC);
				final var s = rs & 15;
				final var r = rs >> 4;
				if (s == 0) {
					if (r < 15) {
						break;
					}
					k += 16;
					continue;
				}
				k += r;
				final var z = dctZigZag[k];
				component.blockData[offset + z] = receiveAndExtend(s);
				k++;
			}
		}

		public void decodeDCFirst(Component component, int offset) {
			final var t = decodeHuffman(component.huffmanTableDC);
			final var diff = t == 0 ? 0 : receiveAndExtend(t) << successive;
			component.blockData[offset] = component.pred += diff;
		}

		public void decodeDCSuccessive(Component component, int offset) {
			component.blockData[offset] |= readBit() << successive;
		}

		public void decodeACFirst(Component component, int offset) {
			if (eobrun > 0) {
				eobrun--;
				return;
			}
			var k = spectralStart;
			var e = spectralEnd;
			while (k <= e) {
				final var rs = decodeHuffman(component.huffmanTableAC);
				final var s = rs & 15;
				final var r = rs >> 4;
				if (s == 0) {
					if (r < 15) {
						eobrun = receive(r) + (1 << r) - 1;
						break;
					}
					k += 16;
					continue;
				}
				k += r;
				final var z = dctZigZag[k];
				component.blockData[offset + z] = receiveAndExtend(s) * (1 << successive);
				k++;
			}
		}

		public void decodeACSuccessive(Component component, int offset) {
			var k = spectralStart;
			final var e = spectralEnd;
			var r = 0;
			int s;
			int rs;
			while (k <= e) {
				final var z = dctZigZag[k];
				switch (successiveACState) {
				case 0:
					rs = decodeHuffman(component.huffmanTableAC);
					s = rs & 15;
					r = rs >> 4;
					if (s == 0) {
						if (r < 15) {
							eobrun = receive(r) + (1 << r);
							successiveACState = 4;
						} else {
							r = 16;
							successiveACState = 1;
						}
					} else {
						if (s != 1) {
							throw new JpegError("invalid ACn encoding");
						}
						successiveACNextValue = receiveAndExtend(s);
						successiveACState = (r != 0) ? 2 : 3;
					}
					continue;
				case 1:
				case 2: {
					if (component.blockData[offset + z] != 0) {
						component.blockData[offset + z] += readBit() << successive;
					} else {
						r--;
						if (r == 0) {
							successiveACState = successiveACState == 2 ? 3 : 0;
						}
					}
					break;
				}
				case 3: {
					if (component.blockData[offset + z] != 0) {
						component.blockData[offset + z] += readBit() << successive;
					} else {
						component.blockData[offset + z] = successiveACNextValue << successive;
						successiveACState = 0;
					}
					break;
				}
				case 4: {
					if (component.blockData[offset + z] != 0) {
						component.blockData[offset + z] += readBit() << successive;
					}
					break;
				}
				}
				k++;
			}
			if (successiveACState == 4) {
				eobrun--;
				if (eobrun == 0) {
					successiveACState = 0;
				}
			}
		}

		public void decodeMcu(Component component, Decoder decoder, int mcu, int row, int col) {
			final var mcuRow = mcu / mcusPerLine | 0;
			final var mcuCol = mcu % mcusPerLine;
			final var blockRow = mcuRow * component.v + row;
			final var blockCol = mcuCol * component.h + col;
			final var offset = getBlockBufferOffset(component, blockRow, blockCol);
			decoder.decode(component, offset);
		}

		public void decodeBlock(Component component, Decoder decoder, int mcu) {
			final var blockRow = mcu / component.blocksPerLine | 0;
			final var blockCol = mcu % component.blocksPerLine;
			final var offset = getBlockBufferOffset(component, blockRow, blockCol);
			decoder.decode(component, offset);
		}

		public int decodeScan() {
			final var componentsLength = components.size();
			Component component;
			int i, j, k, n;
			Decoder decodeFn;
			if (progressive) {
				if (spectralStart == 0) {
					decodeFn = successivePrev == 0 ? this::decodeDCFirst : this::decodeDCSuccessive;
				} else {
					decodeFn = successivePrev == 0 ? this::decodeACFirst : this::decodeACSuccessive;
				}
			} else {
				decodeFn = this::decodeBaseline;
			}
			var mcu = 0;
			FileMarker fileMarker;
			int mcuExpected;
			if (componentsLength == 1) {
				mcuExpected = components.get(0).blocksPerLine * components.get(0).blocksPerColumn;
			} else {
				mcuExpected = mcusPerLine * frame.mcusPerColumn;
			}
			int h, v;
			while (mcu < mcuExpected) {
				final var mcuToRead = (resetInterval != 0) ? Math.min(mcuExpected - mcu, resetInterval) : mcuExpected;
				for (i = 0; i < componentsLength; i++) {
					components.get(i).pred = 0;
				}
				eobrun = 0;
				if (componentsLength == 1) {
					component = components.get(0);
					for (n = 0; n < mcuToRead; n++) {
						decodeBlock(component, decodeFn, mcu);
						mcu++;
					}
				} else {
					for (n = 0; n < mcuToRead; n++) {
						for (i = 0; i < componentsLength; i++) {
							component = components.get(i);
							h = component.h;
							v = component.v;
							for (j = 0; j < v; j++) {
								for (k = 0; k < h; k++) {
									decodeMcu(component, decodeFn, mcu, j, k);
								}
							}
						}
						mcu++;
					}
				}
				bitsCount = 0;
				fileMarker = findNextFileMarker(data, offset, 0 /* TODO */);
				if (fileMarker != null && fileMarker.invalid != null) {
					// (0, _util.warn)('decodeScan - unexpected MCU data, next marker is: ' +
					// fileMarker.invalid);
					offset = fileMarker.offset;
				}
				final int marker = (fileMarker != null) ? fileMarker.marker : 0;
				if ((marker == 0) || marker <= 0xFF00) {
					throw new JpegError("marker was not found: " + Integer.toHexString(marker));
				}
				if (marker >= 0xFFD0 && marker <= 0xFFD7) {
					offset += 2;
				} else {
					break;
				}
			}
			fileMarker = findNextFileMarker(data, offset, 0 /* TODO */);
			if (fileMarker != null && fileMarker.invalid != null) {
				// (0, _util.warn)('decodeScan - unexpected Scan data, next marker is: ' +
				// fileMarker.invalid);
				offset = fileMarker.offset;
			}
			return offset - startOffset;

		}
	}

	public static void quantizeAndInverse(Component component, int blockBufferOffset, int[] p) {
		final var qt = component.quantizationTable;
		final var blockData = component.blockData;
		int v0, v1, v2, v3, v4, v5, v6, v7;
		int p0, p1, p2, p3, p4, p5, p6, p7;
		int t;
		if (qt == null) {
			throw new JpegError("missing required Quantization Table.");
		}
		for (var row = 0; row < 64; row += 8) {
			p0 = blockData[blockBufferOffset + row];
			p1 = blockData[blockBufferOffset + row + 1];
			p2 = blockData[blockBufferOffset + row + 2];
			p3 = blockData[blockBufferOffset + row + 3];
			p4 = blockData[blockBufferOffset + row + 4];
			p5 = blockData[blockBufferOffset + row + 5];
			p6 = blockData[blockBufferOffset + row + 6];
			p7 = blockData[blockBufferOffset + row + 7];
			p0 *= qt[row];
			if ((p1 | p2 | p3 | p4 | p5 | p6 | p7) == 0) {
				t = dctSqrt2 * p0 + 512 >> 10;
				p[row] = t;
				p[row + 1] = t;
				p[row + 2] = t;
				p[row + 3] = t;
				p[row + 4] = t;
				p[row + 5] = t;
				p[row + 6] = t;
				p[row + 7] = t;
				continue;
			}
			p1 *= qt[row + 1];
			p2 *= qt[row + 2];
			p3 *= qt[row + 3];
			p4 *= qt[row + 4];
			p5 *= qt[row + 5];
			p6 *= qt[row + 6];
			p7 *= qt[row + 7];
			v0 = dctSqrt2 * p0 + 128 >> 8;
			v1 = dctSqrt2 * p4 + 128 >> 8;
			v2 = p2;
			v3 = p6;
			v4 = dctSqrt1d2 * (p1 - p7) + 128 >> 8;
			v7 = dctSqrt1d2 * (p1 + p7) + 128 >> 8;
			v5 = p3 << 4;
			v6 = p5 << 4;
			v0 = v0 + v1 + 1 >> 1;
			v1 = v0 - v1;
			t = v2 * dctSin6 + v3 * dctCos6 + 128 >> 8;
			v2 = v2 * dctCos6 - v3 * dctSin6 + 128 >> 8;
			v3 = t;
			v4 = v4 + v6 + 1 >> 1;
			v6 = v4 - v6;
			v7 = v7 + v5 + 1 >> 1;
			v5 = v7 - v5;
			v0 = v0 + v3 + 1 >> 1;
			v3 = v0 - v3;
			v1 = v1 + v2 + 1 >> 1;
			v2 = v1 - v2;
			t = v4 * dctSin3 + v7 * dctCos3 + 2048 >> 12;
			v4 = v4 * dctCos3 - v7 * dctSin3 + 2048 >> 12;
			v7 = t;
			t = v5 * dctSin1 + v6 * dctCos1 + 2048 >> 12;
			v5 = v5 * dctCos1 - v6 * dctSin1 + 2048 >> 12;
			v6 = t;
			p[row] = v0 + v7;
			p[row + 7] = v0 - v7;
			p[row + 1] = v1 + v6;
			p[row + 6] = v1 - v6;
			p[row + 2] = v2 + v5;
			p[row + 5] = v2 - v5;
			p[row + 3] = v3 + v4;
			p[row + 4] = v3 - v4;
		}
		for (var col = 0; col < 8; ++col) {
			p0 = p[col];
			p1 = p[col + 8];
			p2 = p[col + 16];
			p3 = p[col + 24];
			p4 = p[col + 32];
			p5 = p[col + 40];
			p6 = p[col + 48];
			p7 = p[col + 56];
			if ((p1 | p2 | p3 | p4 | p5 | p6 | p7) == 0) {
				t = dctSqrt2 * p0 + 8192 >> 14;
				t = t < -2040 ? 0 : t >= 2024 ? 255 : t + 2056 >> 4;
				blockData[blockBufferOffset + col] = t;
				blockData[blockBufferOffset + col + 8] = t;
				blockData[blockBufferOffset + col + 16] = t;
				blockData[blockBufferOffset + col + 24] = t;
				blockData[blockBufferOffset + col + 32] = t;
				blockData[blockBufferOffset + col + 40] = t;
				blockData[blockBufferOffset + col + 48] = t;
				blockData[blockBufferOffset + col + 56] = t;
				continue;
			}
			v0 = dctSqrt2 * p0 + 2048 >> 12;
			v1 = dctSqrt2 * p4 + 2048 >> 12;
			v2 = p2;
			v3 = p6;
			v4 = dctSqrt1d2 * (p1 - p7) + 2048 >> 12;
			v7 = dctSqrt1d2 * (p1 + p7) + 2048 >> 12;
			v5 = p3;
			v6 = p5;
			v0 = (v0 + v1 + 1 >> 1) + 4112;
			v1 = v0 - v1;
			t = v2 * dctSin6 + v3 * dctCos6 + 2048 >> 12;
			v2 = v2 * dctCos6 - v3 * dctSin6 + 2048 >> 12;
			v3 = t;
			v4 = v4 + v6 + 1 >> 1;
			v6 = v4 - v6;
			v7 = v7 + v5 + 1 >> 1;
			v5 = v7 - v5;
			v0 = v0 + v3 + 1 >> 1;
			v3 = v0 - v3;
			v1 = v1 + v2 + 1 >> 1;
			v2 = v1 - v2;
			t = v4 * dctSin3 + v7 * dctCos3 + 2048 >> 12;
			v4 = v4 * dctCos3 - v7 * dctSin3 + 2048 >> 12;
			v7 = t;
			t = v5 * dctSin1 + v6 * dctCos1 + 2048 >> 12;
			v5 = v5 * dctCos1 - v6 * dctSin1 + 2048 >> 12;
			v6 = t;
			p0 = v0 + v7;
			p7 = v0 - v7;
			p1 = v1 + v6;
			p6 = v1 - v6;
			p2 = v2 + v5;
			p5 = v2 - v5;
			p3 = v3 + v4;
			p4 = v3 - v4;
			p0 = p0 < 16 ? 0 : p0 >= 4080 ? 255 : p0 >> 4;
			p1 = p1 < 16 ? 0 : p1 >= 4080 ? 255 : p1 >> 4;
			p2 = p2 < 16 ? 0 : p2 >= 4080 ? 255 : p2 >> 4;
			p3 = p3 < 16 ? 0 : p3 >= 4080 ? 255 : p3 >> 4;
			p4 = p4 < 16 ? 0 : p4 >= 4080 ? 255 : p4 >> 4;
			p5 = p5 < 16 ? 0 : p5 >= 4080 ? 255 : p5 >> 4;
			p6 = p6 < 16 ? 0 : p6 >= 4080 ? 255 : p6 >> 4;
			p7 = p7 < 16 ? 0 : p7 >= 4080 ? 255 : p7 >> 4;
			blockData[blockBufferOffset + col] = p0;
			blockData[blockBufferOffset + col + 8] = p1;
			blockData[blockBufferOffset + col + 16] = p2;
			blockData[blockBufferOffset + col + 24] = p3;
			blockData[blockBufferOffset + col + 32] = p4;
			blockData[blockBufferOffset + col + 40] = p5;
			blockData[blockBufferOffset + col + 48] = p6;
			blockData[blockBufferOffset + col + 56] = p7;
		}
	}

	public static int[] buildComponentData(Frame frame, Component component) {
		final var blocksPerLine = component.blocksPerLine;
		final var blocksPerColumn = component.blocksPerColumn;
		final var computationBuffer = new int[64];
		for (var blockRow = 0; blockRow < blocksPerColumn; blockRow++) {
			for (var blockCol = 0; blockCol < blocksPerLine; blockCol++) {
				final var offset = getBlockBufferOffset(component, blockRow, blockCol);
				quantizeAndInverse(component, offset, computationBuffer);
			}
		}
		return component.blockData;
	}

	public static int clamp0to255(int a) {
		return a <= 0 ? 0 : a >= 255 ? 255 : a;
	}

	public static interface IntIntFunction {
		int call(int x);
	}

	public static FileMarker findNextFileMarker(ByteBuffer data, int currentPos, int startPos) {
		IntIntFunction peekUint16 = (pos) -> {
			return (data.get(pos) & 0xFF) << 8 | (data.get(pos + 1) & 0xFF);
		};
		final var maxPos = data.remaining() - 1;
		var newPos = startPos < currentPos ? startPos : currentPos;
		if (currentPos >= maxPos) {
			return null;
		}
		final var currentMarker = peekUint16.call(currentPos);
		if (currentMarker >= 0xFFC0 && currentMarker <= 0xFFFE) {
			return new FileMarker(null, currentMarker, currentPos);
		}
		var newMarker = peekUint16.call(newPos);
		while (!(newMarker >= 0xFFC0 && newMarker <= 0xFFFE)) {
			if (++newPos >= maxPos) {
				return null;
			}
			newMarker = peekUint16.call(newPos);
		}
		return new FileMarker(Integer.toHexString(currentMarker), newMarker, newPos);
	}

	private final Object decodeTransform;
	private final int colorTransform;
	private int width;
	private int height;
	private Jfif jfif;
	private Adobe adobe;
	private List<MainComponent> components = new BadList<>();
	private int numComponents;

	public GarbageWc3Jpeg() {
		decodeTransform = null;
		colorTransform = -1;
		width = 0;
		height = 0;
	}

	public void parse(ByteBuffer data) {
		new Parser(data).parse();
	}

	private static final class Jfif {
		private int majorVersion;
		private int minorVersion;
		private int densityUnits;
		private int xDensity;
		private int yDensity;
		private int thumbWidth;
		private int thumbHeight;
		private ByteBuffer thumbData;

		public Jfif(int majorVersion, int minorVersion, int densityUnits, int xDensity, int yDensity, int thumbWidth,
				int thumbHeight, ByteBuffer thumbData) {
			this.majorVersion = majorVersion;
			this.minorVersion = minorVersion;
			this.densityUnits = densityUnits;
			this.xDensity = xDensity;
			this.yDensity = yDensity;
			this.thumbWidth = thumbWidth;
			this.thumbHeight = thumbHeight;
			this.thumbData = thumbData;

		}
	}

	private static final class Adobe {
		private int version;
		private int flags0;
		private int flags1;
		private int transformCode;

		public Adobe(int version, int flags0, int flags1, int transformCode) {
			this.version = version;
			this.flags0 = flags0;
			this.flags1 = flags1;
			this.transformCode = transformCode;
		}
	}

	private final class Parser {
		private ByteBuffer data;
		private int offset;
		private Jfif jfif;
		private Adobe adobe;
		private Frame frame;
		private int resetInterval;
		private final int[][] quantizationTables;
		private final List<List<Object>> huffmanTablesDC;
		private final List<List<Object>> huffmanTablesAC;

		public Parser(ByteBuffer data) {
			this.data = data;
			this.offset = 0;
			this.jfif = null;
			this.adobe = null;

			this.quantizationTables = new int[16][];

			huffmanTablesDC = new BadList<>();
			huffmanTablesAC = new BadList<>();
		}

		private int readUint16() {
			final var value = data.get(offset) << 8 | (data.get(offset + 1) & 0xFF);
			offset += 2;
			return value & 0xFFFF;
		}

		private ByteBuffer readDataBlock() {
			final var length = readUint16();
			var endOffset = offset + length - 2;
			final var fileMarker = findNextFileMarker(data, endOffset, offset);
			if (fileMarker != null && fileMarker.invalid != null) {
				// (0, _util.warn)('readDataBlock - incorrect length, next marker is: ' +
				// fileMarker.invalid);
				endOffset = fileMarker.offset;
			}
			final var array = data.slice(offset, endOffset - offset);
			offset += array.remaining();
			return array;
		}

		private void prepareComponents(Frame frame) {
			final var mcusPerLine = (int) Math.ceil(frame.samplesPerLine / 8 / frame.maxH);
			final var mcusPerColumn = (int) Math.ceil(frame.scanLines / 8 / frame.maxV);
			for (var i = 0; i < frame.components.size(); i++) {
				var component = frame.components.get(i);
				final var blocksPerLine = (int) Math
						.ceil(Math.ceil(frame.samplesPerLine / 8) * component.h / frame.maxH);
				final var blocksPerColumn = (int) Math.ceil(Math.ceil(frame.scanLines / 8) * component.v / frame.maxV);
				final var blocksPerLineForMcu = mcusPerLine * component.h;
				final var blocksPerColumnForMcu = mcusPerColumn * component.v;
				final var blocksBufferSize = 64 * blocksPerColumnForMcu * (blocksPerLineForMcu + 1);
				component.blockData = new int[blocksBufferSize];
				component.blocksPerLine = blocksPerLine;
				component.blocksPerColumn = blocksPerColumn;
			}
			frame.mcusPerLine = mcusPerLine;
			frame.mcusPerColumn = mcusPerColumn;

		}

		public void parse() {
			var fileMarker = readUint16();
			if (fileMarker != 0xFFD8) {
				throw new JpegError("SOI not found: " + Integer.toHexString(fileMarker));
			}
			fileMarker = readUint16();
			while (fileMarker != 0xFFD9) {
				int i, j, l;
				switch (fileMarker) {
				case 0xFFE0:
				case 0xFFE1:
				case 0xFFE2:
				case 0xFFE3:
				case 0xFFE4:
				case 0xFFE5:
				case 0xFFE6:
				case 0xFFE7:
				case 0xFFE8:
				case 0xFFE9:
				case 0xFFEA:
				case 0xFFEB:
				case 0xFFEC:
				case 0xFFED:
				case 0xFFEE:
				case 0xFFEF:
				case 0xFFFE:
					var appData = readDataBlock();
					if (fileMarker == 0xFFE0) {
						if (appData.get(0) == (byte) 0x4A && appData.get(1) == (byte) 0x46
								&& appData.get(2) == (byte) 0x49 && appData.get(3) == (byte) 0x46
								&& appData.get(4) == 0) {
							jfif = new Jfif(appData.get(5), appData.get(6), appData.get(7),
									(appData.get(8) & 0xFF) << 8 | (appData.get(9) & 0xFF),
									appData.get(10) << 8 | appData.get(11), appData.get(12), appData.get(13),
									appData.slice(14, 3 * appData.get(12) * appData.get(13)));
						}
					}
					if (fileMarker == 0xFFEE) {
						if (appData.get(0) == (byte) 0x41 && appData.get(1) == (byte) 0x64
								&& appData.get(2) == (byte) 0x6F && appData.get(3) == (byte) 0x62
								&& appData.get(4) == (byte) 0x65) {
							adobe = new Adobe((appData.get(5) & 0xFF) << 8 | (appData.get(6) & 0xFF),
									(appData.get(7) & 0xFF) << 8 | (appData.get(8) & 0xFF),
									(appData.get(9) & 0xFF) << 8 | (appData.get(10) & 0xFF), appData.get(11));
						}
					}
					break;
				case 0xFFDB:
					var quantizationTablesLength = readUint16();
					var quantizationTablesEnd = quantizationTablesLength + offset - 2;
					int z;
					while (offset < quantizationTablesEnd) {
						final var quantizationTableSpec = data.get(offset++);
						final var tableData = new int[64];
						if (quantizationTableSpec >> 4 == 0) {
							for (j = 0; j < 64; j++) {
								z = dctZigZag[j];
								tableData[z] = data.get(offset++);
							}
						} else if (quantizationTableSpec >> 4 == 1) {
							for (j = 0; j < 64; j++) {
								z = dctZigZag[j];
								tableData[z] = readUint16();
							}
						} else {
							throw new JpegError("DQT - invalid table spec");
						}
						quantizationTables[quantizationTableSpec & 15] = tableData;
					}
					break;
				case 0xFFC0:
				case 0xFFC1:
				case 0xFFC2:
					if (frame != null) {
						throw new JpegError("Only single frame JPEGs supported");
					}
					readUint16();
					frame = new Frame();
					frame.extended = fileMarker == 0xFFC1;
					frame.progressive = fileMarker == 0xFFC2;
					frame.precision = data.get(offset++);
					frame.scanLines = readUint16();
					frame.samplesPerLine = readUint16();
//			          frame.components = [];
//			          frame.componentIds = {};
					var componentsCount = data.get(offset++);
					int componentId;
					var maxH = 0;
					var maxV = 0;
					for (i = 0; i < componentsCount; i++) {
						componentId = data.get(offset);
						final var h = data.get(offset + 1) >> 4;
						final var v = data.get(offset + 1) & 15;
						if (maxH < h) {
							maxH = h;
						}
						if (maxV < v) {
							maxV = v;
						}
						final var qId = data.get(offset + 2);
						frame.components.add(new Component(h, v, qId, null));
						l = frame.components.size();
						;
						frame.componentIds.set(componentId, l - 1);
						offset += 3;
					}
					frame.maxH = maxH;
					frame.maxV = maxV;
					prepareComponents(frame);
					break;
				case 0xFFC4:
					var huffmanLength = readUint16();
					for (i = 2; i < huffmanLength;) {
						final var huffmanTableSpec = data.get(offset++);
						final var codeLengths = new byte[16];
						var codeLengthSum = 0;
						for (j = 0; j < 16; j++, offset++) {
							codeLengthSum += codeLengths[j] = data.get(offset);
						}
						final var huffmanValues = new byte[codeLengthSum];
						for (j = 0; j < codeLengthSum; j++, offset++) {
							huffmanValues[j] = data.get(offset);
						}
						i += 17 + codeLengthSum;
						(huffmanTableSpec >> 4 == 0 ? huffmanTablesDC : huffmanTablesAC).set(huffmanTableSpec & 15,
								buildHuffmanTable(codeLengths, huffmanValues));
					}
					break;
				case 0xFFDD:
					readUint16();
					resetInterval = readUint16();
					break;
				case 0xFFDA:
					readUint16();
					var selectorsCount = data.get(offset++) & 0xFF;
					List<Component> components = new BadList<>();
					Component component;
					for (i = 0; i < selectorsCount; i++) {
						final var componentIndex = frame.componentIds.get(data.get(offset++) & 0xFF);
						component = frame.components.get(componentIndex);
						final var tableSpec = data.get(offset++) & 0xFF;
						component.huffmanTableDC = huffmanTablesDC.get(tableSpec >> 4);
						component.huffmanTableAC = huffmanTablesAC.get(tableSpec & 15);
						components.add(component);
					}
					var spectralStart = data.get(offset++) & 0xFF;
					var spectralEnd = data.get(offset++) & 0xFF;
					var successiveApproximation = data.get(offset++) & 0xFF;
					var processed = new DecodeScanner(data, offset, frame, components, resetInterval, spectralStart,
							spectralEnd, successiveApproximation >> 4, successiveApproximation & 15).decodeScan();
					offset += processed;
					break;
				case 0xFFFF:
					if (data.get(offset) != (byte) 0xFF) {
						offset--;
					}
					break;
				default:
					if (data.get(offset - 3) == (byte) 0xFF && data.get(offset - 2) >= (byte) 0xC0
							&& data.get(offset - 2) <= (byte) 0xFE) {
						offset -= 3;
						break;
					}
					throw new JpegError("unknown marker " + Integer.toHexString(fileMarker));
				}
				fileMarker = readUint16();
			}
			GarbageWc3Jpeg.this.width = frame.samplesPerLine;
			GarbageWc3Jpeg.this.height = frame.scanLines;
			GarbageWc3Jpeg.this.jfif = jfif;
			GarbageWc3Jpeg.this.adobe = adobe;
			GarbageWc3Jpeg.this.components = new BadList<>();
			for (int i = 0; i < frame.components.size(); i++) {
				Component component = frame.components.get(i);
				final var quantizationTable = quantizationTables[component.quantizationId];
				if (quantizationTable != null) {
					component.quantizationTable = quantizationTable;
				}
				GarbageWc3Jpeg.this.components
						.add(new MainComponent(buildComponentData(frame, component), component.h / frame.maxH,
								component.v / frame.maxV, component.blocksPerLine, component.blocksPerColumn));
			}
			GarbageWc3Jpeg.this.numComponents = GarbageWc3Jpeg.this.components.size();
		}
	}

	public byte[] getData(byte[] data) {
		final var components = this.components;
		final var lineData = new byte[(components.get(0).blocksPerLine << 3) * components.get(0).blocksPerColumn * 8];

		// NOTICE: This forces BGR->RGB conversion without adding any costs, since
		// really we know this is going to be a hacky BGRA BLP file.
		var temp = components.get(0);
		components.set(0, components.get(2));
		components.set(2, temp);

		for (int i = 0, numComponents = components.size(); i < numComponents; i++) {
			final var component = components.get(i);
			final var blocksPerLine = component.blocksPerLine;
			final var blocksPerColumn = component.blocksPerColumn;
			final var samplesPerLine = blocksPerLine << 3;
			int j, k, ll = 0;
			var lineOffset = 0;

			for (var blockRow = 0; blockRow < blocksPerColumn; blockRow++) {
				final var scanLine = blockRow << 3;

				for (var blockCol = 0; blockCol < blocksPerLine; blockCol++) {
					final var bufferOffset = getBlockBufferOffset(component, blockRow, blockCol);
					int offset2 = 0, sample = blockCol << 3;

					for (j = 0; j < 8; j++) {
						var lineOffsetInterior = (scanLine + j) * samplesPerLine;

						for (k = 0; k < 8; k++) {
							lineData[lineOffsetInterior + sample
									+ k] = (byte) component.output[bufferOffset + offset2++];
						}
					}
				}
			}

			var offset = i;

			for (var y = 0; y < this.height; y++) {
				for (var x = 0; x < this.width; x++) {
					data[offset] = lineData[y * samplesPerLine + x];
					offset += numComponents;
				}
			}
		}

		return data;
	}

	private Raster getRaster() {
		
		BufferedImage b = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

		final var components = this.components;
		final var lineData = new byte[(components.get(0).blocksPerLine << 3) * components.get(0).blocksPerColumn * 8];

		// NOTICE: This forces BGR->RGB conversion without adding any costs, since
		// really we know this is going to be a hacky BGRA BLP file.
//		var temp = components.get(0);
//		components.set(0, components.get(2));
//		components.set(2, temp);
		
		for (int i = 0, numComponents = components.size(); i < numComponents; i++) {
			final var component = components.get(i);
			final var blocksPerLine = component.blocksPerLine;
			final var blocksPerColumn = component.blocksPerColumn;
			final var samplesPerLine = blocksPerLine << 3;
			int j, k, ll = 0;
			var lineOffset = 0;

			for (var blockRow = 0; blockRow < blocksPerColumn; blockRow++) {
				final var scanLine = blockRow << 3;

				for (var blockCol = 0; blockCol < blocksPerLine; blockCol++) {
					final var bufferOffset = getBlockBufferOffset(component, blockRow, blockCol);
					int offset2 = 0, sample = blockCol << 3;

					for (j = 0; j < 8; j++) {
						var lineOffsetInterior = (scanLine + j) * samplesPerLine;

						for (k = 0; k < 8; k++) {
							lineData[lineOffsetInterior + sample
									+ k] = (byte) component.output[bufferOffset + offset2++];
						}
					}
				}
			}

			for (var y = 0; y < this.height; y++) {
				for (var x = 0; x < this.width; x++) {
					b.setRGB(x, y, b.getRGB(x, y) | (lineData[y * samplesPerLine + x] & 0xFF) << (8 * i));
				}
			}
		}

		return b.getRaster();
	}

	public static Raster read(byte[] bytesToRead) {
		GarbageWc3Jpeg garbageWc3Jpeg = new GarbageWc3Jpeg();
		garbageWc3Jpeg.parse(ByteBuffer.wrap(bytesToRead));
		return garbageWc3Jpeg.getRaster();
	}

}
