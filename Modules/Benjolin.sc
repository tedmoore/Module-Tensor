/*

@misc{benjolinsc,
  url={https://scsynth.org/t/benjolin-inspired-instrument/1074/1},
  title={Benjolin inspired instrument},
  author={Hyppasus},
  journal={SuperCollider Forum}
}

*/

Benjolin : MT_Module {

	var <synth, <cb;

	*initClass {
		StartUp.defer {
			SynthDef(\benjolin_mod,{
				arg outBus = 0, pauseGate = 1, gate = 1, cb;
				var freq1= 40, freq2=4, scale=1, rungler1=0.16, rungler2=0.0, runglerFiltMul=9, loop=0, filtFreq=40, q=0.82, gain=1, filterType=0, outSignalL=1,outSignalR=3;

				var pulse1, pulse2, tri1, tri2, sh0, sh1, sh2, sh3, sh4, sh5, sh6, sh7, sh8=1, rungler, pwm, filt, output;
				var sr;
				var pulse2freq, feedback, localin, filters;

				# freq1, freq2, rungler1, rungler2, runglerFiltMul, scale, loop, filterType, filtFreq, q, gain, outSignalL, outSignalR = In.kr(cb,13);

				localin = LocalIn.ar(2,0);
				rungler = localin.at(0);
				feedback = localin.at(1);

				sr = SampleDur.ir;
				//sr = ControlDur.ir;
				tri1 = LFTri.ar((rungler*rungler1)+freq1);
				tri2 = LFTri.ar((rungler*rungler2)+freq2);
				pulse1 = PulseDPW.ar((rungler*rungler1)+freq1);
				pulse2 = PulseDPW.ar((rungler*rungler2)+freq2);

				//pwm = tri1 > tri2;
				pwm = BinaryOpUGen('>', (tri1 + tri2),(0));

				pulse1 = ((feedback*loop)+(pulse1* (loop* -1 +1)));
				sh0 = BinaryOpUGen('>', pulse1, 0.5);
				sh0 = BinaryOpUGen('==', (sh8 > sh0), (sh8 < sh0));
				sh0 = (sh0 * -1) + 1;

				sh1 = DelayN.ar(Latch.ar(sh0,pulse2),0.01,sr);
				sh2 = DelayN.ar(Latch.ar(sh1,pulse2),0.01,sr*2);
				sh3 = DelayN.ar(Latch.ar(sh2,pulse2),0.01,sr*3);
				sh4 = DelayN.ar(Latch.ar(sh3,pulse2),0.01,sr*4);
				sh5 = DelayN.ar(Latch.ar(sh4,pulse2),0.01,sr*5);
				sh6 = DelayN.ar(Latch.ar(sh5,pulse2),0.01,sr*6);
				sh7 = DelayN.ar(Latch.ar(sh6,pulse2),0.01,sr*7);
				sh8 = DelayN.ar(Latch.ar(sh7,pulse2),0.01,sr*8);

				//rungler = ((sh6/8)+(sh7/4)+(sh8/2)); //original circuit
				//rungler = ((sh5/16)+(sh6/8)+(sh7/4)+(sh8/2));

				rungler = ((sh1/2.pow(8))+(sh2/2.pow(7))+(sh3/2.pow(6))+(sh4/2.pow(5))+(sh5/2.pow(4))+(sh6/2.pow(3))+(sh7/2.pow(2))+(sh8/2.pow(1)));

				feedback = rungler;
				rungler = (rungler * scale.linlin(0,1,0,127));
				rungler = rungler.midicps;

				LocalOut.ar([rungler,feedback]);

				filters = [
					//LPF.ar(pwm,(rungler*runglerFiltMul)+filtFreq),
					RLPF.ar(pwm,(rungler*runglerFiltMul)+filtFreq,q* -1 +1,gain),
					VADiodeFilter.ar(pwm,(rungler*runglerFiltMul)+filtFreq,q* -1 + 1,gain),
					//BMoog.ar(pwm,(rungler*runglerFiltMul)+filtFreq,q,0,gain),
					RHPF.ar(pwm,(rungler*runglerFiltMul)+filtFreq,q* -1 +1,gain),
					SVF.ar(pwm,(rungler*runglerFiltMul)+filtFreq,q,1,0,0,0,0,gain),
					DFM1.ar(pwm,(rungler*runglerFiltMul)+filtFreq,q,gain,1)
				];

				filt = SelectX.ar(filterType % filters.size,filters);

				output = [
					SelectX.ar(outSignalL,[tri1, pulse1, tri2, pulse2, pwm, sh0, filt]),
					SelectX.ar(outSignalR,[tri1, pulse1, tri2, pulse2, pwm, sh0, filt])
				];

				output = Sanitize.ar(output);

				output = LeakDC.ar(output, 0.99).tanh.softclip;

				output = output * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				output = output * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);

				Out.ar(outBus,output);
			}).add
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,13);

		synth = Synth(\benjolin_mod,[
			\cb,cb,
			\outBus,outBus_
		],target);

		this.addSlider(
			label: \freq1,
			controlSpec: ControlSpec( 20.0, 14000.0, \exp),
			action: nil,
			initVal: 100,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \freq2,
			controlSpec: ControlSpec( 0.1, 14000.0, \exp),
			action: nil,
			initVal: 5,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \rungler1,
			controlSpec: ControlSpec( 0.0, 1.0, \lin) ,
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \rungler2,
			controlSpec: ControlSpec( 0.0, 1.0, \lin),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(3),synth)
		);

		this.addSlider(
			label: \runglerFilt,
			controlSpec: ControlSpec( 0.0, 1.0, \lin),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(4),synth)
		);

		this.addSlider(
			label: \scale,
			controlSpec: ControlSpec( 0.0, 1.0, \lin),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(5),synth)
		);

		this.addSlider(
			label: \loop,
			controlSpec: ControlSpec( 0.0, 1.0, \lin),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(6),synth)
		);

		this.addSlider(
			label: \filterType,
			controlSpec: ControlSpec( 0.0, 3.0, \lin),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(7),synth)
		);

		this.addSlider(
			label: \filtFreq,
			controlSpec: ControlSpec( 20.0, 20000.0, \exp),
			action: nil,
			initVal: 3000,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(8),synth)
		);

		this.addSlider(
			label: \q,
			controlSpec: ControlSpec( 0.0, 1.0, \lin),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(9),synth)
		);

		this.addSlider(
			label: \gain,
			controlSpec: ControlSpec( 0.0, 3.0, \lin),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(10),synth)
		);

		this.addSlider(
			label: \outSignalL,
			controlSpec: ControlSpec( 0.0, 6.0, \lin),
			action: nil,
			initVal: 6,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(11),synth)
		);

		this.addSlider(
			label: \outSignalR,
			controlSpec: ControlSpec( 0.0, 6.0, \lin),
			action: nil,
			initVal: 6,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(12),synth)
		);

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
