(
Window.closeAll;
s.options.sampleRate_(44100);
// s.options.sampleRate_(24000);

~indevice = "Fireface UC Mac (24006457)";
~outdevice = "Fireface UC Mac (24006457)";

// ~indevice = "Fireface UCX II (24069002)";
// ~outdevice = "FirefaceUCX II (24069002)";

// ~indevice = "MacBook Pro Microphone";
// ~indevice = nil;
// ~outdevice = "External Headphones";
// ~outdevice = "ZoomAudioD";
// ~outdevice = "MacBook Pro Speakers";
// ~indevice = "Ted’s AirPods P";
// ~outdevice = "Ted’s AirPods P";

// ~loadPath = "test1.sccm";
// ~loadPath = nil;
~loadPath = "260418-luke-100.sccm";
ModuleTensor(s,~indevice,~outdevice,loadPath:~loadPath,action:{
	arg mt;
	// JoystickManager.new;
	// d = mt.save;//.writeArchive(PathName.tmp+/+"test.sccm");
	s.meter;
	"ipconfig getifaddr en0".unixCmdGetStdOut.postln;
	// NetAddr.localAddr.postln;
});
)

MIDIFunc.trace