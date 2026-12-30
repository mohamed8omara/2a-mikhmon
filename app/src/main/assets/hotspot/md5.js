/* Small MD5 (RFC 1321) in plain ES5. Bytes in, bytes out. */
function md5bytes(bytes) {
  function add32(a, b) { return (a + b) & 0xFFFFFFFF; }
  function rol(n, c) { return (n << c) | (n >>> (32 - c)); }
  var K = [], S = [7,12,17,22,7,12,17,22,7,12,17,22,7,12,17,22,
                   5,9,14,20,5,9,14,20,5,9,14,20,5,9,14,20,
                   4,11,16,23,4,11,16,23,4,11,16,23,4,11,16,23,
                   6,10,15,21,6,10,15,21,6,10,15,21,6,10,15,21];
  for (var i = 0; i < 64; i++) K[i] = Math.floor(Math.abs(Math.sin(i + 1)) * 4294967296) | 0;
  var len = bytes.length;
  var bitLen = len * 8;
  var withPad = len + ((len % 64 < 56) ? (56 - len % 64) : (120 - len % 64)) + 8;
  var m = new Array(withPad);
  for (var j = 0; j < withPad; j++) m[j] = 0;
  for (j = 0; j < len; j++) m[j] = bytes[j] & 0xFF;
  m[len] = 0x80;
  for (j = 0; j < 4; j++) m[withPad - 8 + j] = (bitLen >>> (8 * j)) & 0xFF;
  for (j = 4; j < 8; j++) m[withPad - 8 + j] = Math.floor(bitLen / Math.pow(2, 8 * j)) & 0xFF;
  var a0 = 0x67452301, b0 = 0xEFCDAB89, c0 = 0x98BADCFE, d0 = 0x10325476;
  for (var off = 0; off < withPad; off += 64) {
    var M = [];
    for (j = 0; j < 16; j++) M[j] = (m[off + j * 4]) | (m[off + j * 4 + 1] << 8) | (m[off + j * 4 + 2] << 16) | (m[off + j * 4 + 3] << 24);
    var A = a0, B = b0, C = c0, D = d0;
    for (i = 0; i < 64; i++) {
      var F, g;
      if (i < 16) { F = (B & C) | (~B & D); g = i; }
      else if (i < 32) { F = (D & B) | (~D & C); g = (5 * i + 1) % 16; }
      else if (i < 48) { F = B ^ C ^ D; g = (3 * i + 5) % 16; }
      else { F = C ^ (B | ~D); g = (7 * i) % 16; }
      var tmp = D;
      D = C;
      C = B;
      var sum = add32(add32(add32(A, F), K[i]), M[g]);
      B = add32(B, rol(sum, S[i]));
      A = tmp;
    }
    a0 = add32(a0, A); b0 = add32(b0, B); c0 = add32(c0, C); d0 = add32(d0, D);
  }
  var out = [];
  var words = [a0, b0, c0, d0];
  for (i = 0; i < 4; i++) for (j = 0; j < 4; j++) out.push((words[i] >>> (8 * j)) & 0xFF);
  return out;
}
function latin1bytes(s) {
  var b = [];
  for (var i = 0; i < s.length; i++) b.push(s.charCodeAt(i) & 0xFF);
  return b;
}
function hexMD5(s) {
  var b = md5bytes(latin1bytes(s)), out = '';
  for (var i = 0; i < b.length; i++) out += (b[i] < 16 ? '0' : '') + b[i].toString(16);
  return out;
}
