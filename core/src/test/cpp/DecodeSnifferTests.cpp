#include "TestHarness.h"
#include "decode/FormatSniffer.h"

#include <cstring>
#include <vector>

namespace {

vw::Container Sniff(const std::vector<uint8_t>& bytes) { return vw::SniffContainer(bytes.data(), bytes.size()); }

std::vector<uint8_t> Bytes(const char* text) { return std::vector<uint8_t>(text, text + std::strlen(text)); }

std::vector<uint8_t> OggHeader(const char* codecTag) {
  std::vector<uint8_t> bytes = Bytes("OggS");
  bytes.resize(27, 0);  // the page header, then the first packet
  for (const char* p = codecTag; *p != 0; ++p) bytes.push_back(static_cast<uint8_t>(*p));
  bytes.resize(96, 0);
  return bytes;
}

}  // namespace

TEST(SnifferRecognisesWav) {
  std::vector<uint8_t> bytes = Bytes("RIFF\0\0\0\0WAVEfmt ");
  bytes.resize(16, 0);
  std::memcpy(bytes.data() + 8, "WAVE", 4);
  CHECK(Sniff(bytes) == vw::Container::Wav);
}

TEST(SnifferRecognisesFlac) { CHECK(Sniff(Bytes("fLaC\0\0\0\"")) == vw::Container::Flac); }

TEST(SnifferSeparatesVorbisFromOtherOggCodecs) {
  CHECK(Sniff(OggHeader("\x01vorbis")) == vw::Container::OggVorbis);
  CHECK(Sniff(OggHeader("OpusHead")) == vw::Container::Other);
}

TEST(SnifferRecognisesMp3WithAndWithoutId3) {
  CHECK(Sniff(Bytes("ID3\x04\0\0\0\0\0\0")) == vw::Container::Mp3);
  CHECK(Sniff({0xFF, 0xFB, 0x90, 0x00}) == vw::Container::Mp3);
}

TEST(AnId3TagIsMeasuredSoWhatFollowsItCanBeSniffed) {
  std::vector<uint8_t> tag = {'I', 'D', '3', 3, 0, 0, 0, 0, 2, 1};
  CHECK(vw::Id3TagBytes(tag.data(), tag.size()) == 10 + 257);
  tag[5] = 0x10;  // a footer repeats the header after the tag
  CHECK(vw::Id3TagBytes(tag.data(), tag.size()) == 20 + 257);
  CHECK(vw::Id3TagBytes(tag.data(), 9) == 0);
  CHECK(vw::Id3TagBytes(Bytes("fLaC\0\0\0\"  ").data(), 4) == 0);
}

TEST(SnifferRejectsInvalidMpegHeaders) {
  CHECK(Sniff({0xFF, 0xFB, 0xF0, 0x00}) == vw::Container::Other);  // bitrate index 15
  CHECK(Sniff({0xFF, 0xE1, 0x90, 0x00}) == vw::Container::Other);  // layer 0
  CHECK(Sniff({0xFF, 0xFB, 0x9C, 0x00}) == vw::Container::Other);  // sample rate index 3
}

TEST(SnifferSendsMp4AndShortInputToThePlatformDecoder) {
  std::vector<uint8_t> mp4 = Bytes("\0\0\0\x20" "ftypM4A ");
  CHECK(Sniff(mp4) == vw::Container::Other);
  CHECK(Sniff({}) == vw::Container::Other);
  CHECK(Sniff({0xFF}) == vw::Container::Other);
}
