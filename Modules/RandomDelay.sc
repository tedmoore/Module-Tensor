RandomDelay : MT_Module {

	var <synth, buf, cb;

	*initClass {
		StartUp.defer{

			SynthDef(\randomDelayMod_2Chan,{
				arg buf, inBus, outBus = 0, gate = 1, pauseGate = 1, cb;
				var dur,randomRate,minPos,rateMul,impulse,rec,density, n = 6, res, ovdr, fmix, maxPos;
				var in, phs, sig, centerPos, trig, freq, rate, tDelay, maxBufferSpot, bufFrames, pos, half_bufFrames, totalRecTime, trigs;

				//0   1      2          3      4       5       6   7       8   9
				# dur,maxPos,randomRate,minPos,rateMul,impulse,rec,density,res,fmix = In.kr(cb,10);

				in = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				in = Mix(in);

				tDelay = Select.kr(rec,[DelayN.kr(rec,0.1,0.1),rec]);
				in = in * EnvGen.kr(Env.asr(0.1,1,0.1,\lin),rec);
				bufFrames = BufFrames.kr(buf);
				half_bufFrames = bufFrames/2;
				phs = Phasor.ar(0,tDelay,0,half_bufFrames);
				BufWr.ar(in,buf,[phs,half_bufFrames + phs]);
				totalRecTime = PulseCount.kr(Impulse.kr(100) * tDelay) * 0.01;
				totalRecTime;

				freq = min(density/dur,200);
				trig = Select.kr(impulse,[Dust.kr(freq * 2),Impulse.kr(freq)]);
				trigs = Stepper.kr(trig,0,0,n-1,1,(0..(n-1)));
				trigs;
				maxPos = min(min(maxPos,totalRecTime),half_bufFrames);
				minPos = max(dur,minPos);

				sig = Mix(trigs.collect{
					arg tr;
					var ra = Select.kr(randomRate,[1,Demand.kr(tr,0,Dxrand([1/2,3/4,1,5/4,3/2,7/4,2,9/4,5/2,11/4],inf))]);
					var po = TRand.kr(minPos,maxPos,tr);
					var si, fi;

					po = (half_bufFrames + phs) - (po * SampleRate.ir);
					po = po / bufFrames;

					si = GrainBuf.ar(1,tr,dur,buf,ra,po,4);
					fi = VadimFilter.ar(si,TRand.kr(800,8000,tr).lag(0.01),res,2);
					// fi = VAKorg35.ar(si,TRand.kr(800,8000,tr).lag(0.01),res,0.3,1);
					// fi = BMoog.ar(in,TRand.kr(800,8000,tr).lag(0.01),0.2,2,0); // doesn't work?
					si = SelectX.ar(fmix,[si,fi]);
					si = Pan2.ar(si,TRand.kr(-1.0,1.0,tr));
					si;
				});
				sig = Limiter.ar(sig);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				sig = sig * 4.dbamp;
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,10);

		buf = Buffer.alloc(target.server,target.server.sampleRate * 60 * 2);

		synth = Synth(\randomDelayMod_2Chan,[
			\buf,buf,
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb
		],target);

		MT_Toggle(
			parent: this,
			identifier: \rec,
			states: [["Not Rec",Color.black,Color.green],["Recording",Color.black,Color.red]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(6),synth)
		);

		MT_Toggle(
			parent: this,
			identifier: \impulse,
			states: [["Dust",Color.black,Color.gray],["Impulse",Color.black,Color.cyan]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(5),synth)
		);

		MT_Toggle(
			parent: this,
			identifier: \randomRate,
			states: [["Rate: 1",Color.black,Color.gray],["Rate: Random",Color.black,Color.cyan]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \rateMul,
			controlSpec: ControlSpec(0.25,4,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.addSlider(
			label: \density,
			controlSpec: ControlSpec(0.5,100,\exp),
			action: nil,
			initVal: 5,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(7),synth)
		);

		this.addSlider(
			label: \dur,
			controlSpec: ControlSpec(0.1,10,\exp),
			action: nil,
			initVal: 5,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \minDelay,
			controlSpec: ControlSpec(0,60),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.addSlider(
			label: \delayWindow,
			controlSpec: ControlSpec(0,60),
			action: nil,
			initVal: 10,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \resonance,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0.9,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(8),synth)
		);

		this.addSlider(
			label: \filterMix,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(9),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		synth.set(\gate,0);
		buf.free;
		this.removeAssignmentsFromHIDManager;
		win.close;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
