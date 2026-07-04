DualStutter : MT_Module {

	var <synth, tempBuf0, tempBuf1, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_dualStutter,{
				arg inBus,
				outBus,
				pauseGate = 1,
				gate = 1,
				cb,
				tempBuf0,
				tempBuf1;

				var stutterGate0, latchGate0, stutterDur0, rate0, stutterGate1, latchGate1, stutterDur1, rate1;
				var in, sig, wrPhs0, wrPhs1, rdPhs0, rdPhs1, stutterFrames0, stutterFrames1, ffreq, fres,foverdrive,fVolAdj;

				# stutterGate0, latchGate0, stutterDur0, rate0, stutterGate1, latchGate1, stutterDur1, rate1, ffreq, fres, foverdrive, fVolAdj = In.kr(cb,12);

				in = In.ar(inBus,ModuleTensor.numChannelsPerBus);

				// stutter 1
				stutterGate0 = (stutterGate0 + latchGate0).clip(0,1);
				stutterFrames0 = stutterDur0 * SampleRate.ir;
				wrPhs0 = Phasor.ar(0,1-stutterGate0,0,BufFrames.kr(tempBuf0));
				BufWr.ar(in,tempBuf0,wrPhs0);
				wrPhs0 = Latch.ar(wrPhs0,stutterGate0);
				stutterFrames0 = Gate.kr(stutterFrames0,1-latchGate0);
				rate0 = Gate.kr(rate0,1-latchGate0);
				rdPhs0 = ((wrPhs0 - stutterFrames0) + Phasor.ar(stutterGate0,rate0,0,stutterFrames0)) % BufFrames.kr(tempBuf0);
				sig = SelectX.ar(stutterGate0.lag(0.03),[
					in,
					BufRd.ar(ModuleTensor.numChannelsPerBus,tempBuf0,rdPhs0,1,4)
				]);

				// stutter 2
				stutterGate1 = (stutterGate1 + latchGate1).clip(0,1);
				stutterFrames1 = stutterDur1 * SampleRate.ir;
				wrPhs1 = Phasor.ar(0,1-stutterGate1,0,BufFrames.kr(tempBuf1));
				BufWr.ar(sig,tempBuf1,wrPhs1);
				wrPhs1 = Latch.ar(wrPhs1,stutterGate1);
				stutterFrames1 = Gate.kr(stutterFrames1,1-latchGate1);
				rate1 = Gate.kr(rate1,1-latchGate1);
				rdPhs1 = ((wrPhs1 - stutterFrames1) + Phasor.ar(stutterGate1,rate1,0,stutterFrames1)) % BufFrames.kr(tempBuf1);
				sig = SelectX.ar(stutterGate1.lag(0.03),[
					sig,
					BufRd.ar(ModuleTensor.numChannelsPerBus,tempBuf1,rdPhs1,1,4)
				]);

				sig = SelectX.ar((stutterGate0 + latchGate0 + stutterGate1 + latchGate1).clip(0,1).lag(0.03),
					[
						sig,
						VAKorg35.ar(sig,ffreq,fres,foverdrive,0) * fVolAdj.dbamp
					]
				);

				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,12);

		tempBuf0 = Buffer.alloc(target.server,target.server.sampleRate,ModuleTensor.numChannelsPerBus);
		tempBuf1 = Buffer.alloc(target.server,target.server.sampleRate,ModuleTensor.numChannelsPerBus);

		synth = Synth(\cm_dualStutter,[
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb,
			\tempBuf0,tempBuf0,
			\tempBuf1,tempBuf1
		],target);

		2.do({
			arg i;
			MT_Toggle(
				parent: this,
				identifier: "stutter%".format(i).asSymbol,
				states: [["Stutter"+i.asString,Color.black,Color.green],["Release"+i.asString,Color.black,Color.red]],
				action: nil,
				synthParamTarget: SynthParamTarget(cb.subBus(i * 4),synth)
			);

			MT_Toggle(
				parent: this,
				identifier: "latchGate%".format(i).asSymbol,
				states: [["StutLatch"+i.asString,Color.black,Color.green],["(Latch)Rel"+i.asString,Color.black,Color.red]],
				action: nil,
				synthParamTarget: SynthParamTarget(cb.subBus((i * 4) + 1),synth)
			);

			this.addSlider(
				label: "stutterDur%".format(i).asSymbol,
				controlSpec: ControlSpec(0.01,1,\exp),
				action: nil,
				initVal: 0.1,
				initAction: true,
				synthParamTarget: SynthParamTarget(cb.subBus((i * 4) + 2),synth)
			);

			this.addSlider(
				label: "rate%".format(i).asSymbol,
				controlSpec: ControlSpec(0.4,3,\exp),
				action: nil,
				initVal: 1,
				initAction: true,
				synthParamTarget: SynthParamTarget(cb.subBus((i * 4) + 3),synth)
			);
		});

		this.addSlider(
			label: \FFreq,
			controlSpec: ControlSpec(200,20000,\exp),
			action: nil,
			initVal: 20000,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(8),synth)
		);

		this.addSlider(
			label: \FRes,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(9),synth)
		);

		this.addSlider(
			label: \FOvDrv,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(10),synth)
		);

		this.addSlider(
			label: \FVolAdj,
			controlSpec: ControlSpec(-20,20),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(11),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		tempBuf0.free;
		tempBuf1.free;
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
