# rnnoise

# XGram: takes the background noise out of voice messages (voice.c). The calls have a copy of their own in another
# library (tgvoip/BuildRNNoise.cmake). Here it shares one with opus, which it borrowed its math from: every name both have
# gets a prefix, otherwise the linker would quietly mix the two.

set(XGRAM_RNNOISE_DIR "${PROJECT_SOURCE_DIR}/tgvoip/third_party/rnnoise")

add_library(xgram_rnnoise STATIC
  "${XGRAM_RNNOISE_DIR}/src/celt_lpc.c"
  "${XGRAM_RNNOISE_DIR}/src/denoise.c"
  "${XGRAM_RNNOISE_DIR}/src/kiss_fft.c"
  "${XGRAM_RNNOISE_DIR}/src/pitch.c"
  "${XGRAM_RNNOISE_DIR}/src/rnn_data.c"
  "${XGRAM_RNNOISE_DIR}/src/rnn.c"
)
target_include_directories(xgram_rnnoise PUBLIC
  "${XGRAM_RNNOISE_DIR}/include"
)
target_compile_definitions(xgram_rnnoise PRIVATE
  _celt_autocorr=xgrnn_celt_autocorr
  _celt_lpc=xgrnn_celt_lpc
  celt_fir=xgrnn_celt_fir
  celt_iir=xgrnn_celt_iir
  celt_pitch_xcorr=xgrnn_celt_pitch_xcorr
  pitch_downsample=xgrnn_pitch_downsample
  pitch_search=xgrnn_pitch_search
  pitch_filter=xgrnn_pitch_filter
  remove_doubling=xgrnn_remove_doubling

  opus_fft_alloc=xgrnn_fft_alloc
  opus_fft_alloc_twiddles=xgrnn_fft_alloc_twiddles
  opus_fft_alloc_arch_c=xgrnn_fft_alloc_arch_c
  opus_fft_free=xgrnn_fft_free
  opus_fft_free_arch_c=xgrnn_fft_free_arch_c
  opus_fft_impl=xgrnn_fft_impl
  opus_fft_c=xgrnn_fft_c
  opus_ifft_c=xgrnn_ifft_c

  common=xgrnn_common
  compute_band_energy=xgrnn_compute_band_energy
  compute_band_corr=xgrnn_compute_band_corr
  interp_band_gain=xgrnn_interp_band_gain
  compute_dense=xgrnn_compute_dense
  compute_gru=xgrnn_compute_gru
  compute_rnn=xgrnn_compute_rnn
)
